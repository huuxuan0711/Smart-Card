package com.example.smartcard.data.remote.bridge

import com.example.smartcard.BuildConfig
import com.example.smartcard.core.network.EndpointPolicy
import com.example.smartcard.core.session.SessionStore
import com.example.smartcard.data.remote.backend.*
import com.example.smartcard.data.repository.ProjectAccess
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.CardBridgeRepository
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/** Only documented endpoints/flags are consumed. Bridge owns APDU, private keys, receipts and submission. */
class HttpCardBridgeRepository(private val client: BackendClient, private val access: ProjectAccess) : CardBridgeRepository {
    private class Credentials(val scope: ProjectScope, val url: String, val pairing: CharArray)
    @Volatile private var credentials: Credentials? = null
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(BridgeStatus())
    private val authenticationEpoch = java.util.concurrent.atomic.AtomicLong()
    override val state = mutable.asStateFlow()
    override fun configure(scope: ProjectScope, url: String, pairing: String): AppResult<Unit> {
        if (access.actor(scope)?.hasRole(scope.projectId, ProjectRole.APPROVER) != true) return AppResult.Failure(AppFailure("FORBIDDEN", 403))
        val endpoint = EndpointPolicy.normalize(url, BuildConfig.DEBUG)?.takeIf { URI(it).host in setOf("127.0.0.1", "localhost", "10.0.2.2") }
            ?: return AppResult.Failure(AppFailure("SERVER_URL_INVALID"))
        if (pairing.isBlank() || pairing.length > 1024 || pairing.any { it.code !in 33..126 }) return AppResult.Failure(AppFailure("BRIDGE_PAIRING_REQUIRED"))
        forget(); credentials = Credentials(scope, endpoint, pairing.toCharArray())
        return AppResult.Success(Unit)
    }
    override suspend fun connect(scope: ProjectScope, reader: String) = execute(scope) { lease, config ->
        require(reader.isNotBlank() && reader.length <= 256)
        update(config, BridgeStatus())
        client.call(config.url, "/health")
        call(lease, config, "/connect", JSONObject().put("reader", reader))
        val session = JSONObject(call(lease, config, "/session"))
        val supported = try { bool(JSONObject(call(lease, config, "/capabilities")), "quota_supported") }
        catch (e: ApiFailure) { if (e.failure.status == 404) false else throw e }
        // Connecting never inherits a prior PIN-verification flag from another screen or login.
        bool(session, "backend_authenticated")
        BridgeStatus(connected = true, authenticated = false, quotaSupported = supported).also { update(config, it) }
    }
    override suspend fun verifyPin(scope: ProjectScope, pin: String) = execute(scope) { lease, config ->
        val epoch = authenticationEpoch.get()
        if (!mutable.value.connected) throw ApiFailure(AppFailure("CARD_SESSION_EXPIRED"))
        if (!pin.matches(Regex("[0-9]{6,12}"))) throw ApiFailure(AppFailure("PIN_FORMAT_INVALID"))
        update(config, mutable.value.copy(authenticated = false))
        val response = JSONObject(call(lease, config, "/verify-pin", JSONObject().put("pin", pin)))
        if (response.optBoolean("pin_change_required")) throw ApiFailure(AppFailure("PIN_CHANGE_REQUIRED"))
        if (!bool(response, "verified")) throw ApiFailure(AppFailure("PIN_INVALID"))
        val session = JSONObject(call(lease, config, "/session"))
        if (!bool(session, "backend_authenticated")) throw ApiFailure(AppFailure("CARD_SESSION_EXPIRED"))
        if (epoch != authenticationEpoch.get()) throw ApiFailure(AppFailure("CARD_SESSION_EXPIRED"))
        mutable.value.copy(authenticated = true).also { update(config, it) }
    }
    override suspend fun disconnect(scope: ProjectScope): AppResult<Unit> {
        val previous = credentials?.takeIf { it.scope == scope }
        return try { execute(scope) { lease, config -> call(lease, config, "/disconnect", JSONObject()); Unit } }
        finally { if (previous != null && credentials === previous) forget() }
    }
    override suspend fun sign(scope: ProjectScope, challenge: DecisionChallenge, pin: String) = execute(scope) { lease, config ->
        val status = mutable.value
        if (!status.connected || !status.authenticated) throw ApiFailure(AppFailure("CARD_SESSION_EXPIRED"))
        if (challenge.action != "REVOKE_APPROVAL" && !status.quotaSupported) throw ApiFailure(AppFailure("CARD_UPGRADE_REQUIRED"))
        if (!pin.matches(Regex("[0-9]{6,12}"))) throw ApiFailure(AppFailure("PIN_FORMAT_INVALID"))
        val session = JSONObject(call(lease, config, "/session"))
        if (!bool(session, "backend_authenticated")) {
            update(config, status.copy(authenticated = false)); throw ApiFailure(AppFailure("CARD_SESSION_EXPIRED"))
        }
        // Exactly one request. No retry loop, saved PIN or app-side ECDSA implementation.
        bool(JSONObject(call(lease, config, "/decisions/sign", JSONObject().put("challenge_id", challenge.id).put("pin", pin),"${challenge.id}~${challenge.requestId}~${challenge.action}~${challenge.revokesApprovalId.orEmpty()}~${challenge.descriptorHash}")), "backend_accepted")
    }
    override suspend fun changePin(scope: ProjectScope, card: ManagedCard, oldPin: String, newPin: String): AppResult<Boolean> {
        val previous = credentials
        try {
            return execute(scope) { lease, config ->
                if (!mutable.value.connected || card.ownerId != lease.account.id || card.status != "ACTIVE") throw ApiFailure(AppFailure("CARD_SESSION_EXPIRED"))
                if (!oldPin.matches(Regex("[0-9]{6,12}")) || !newPin.matches(Regex("[0-9]{6,12}")) || oldPin == newPin) throw ApiFailure(AppFailure("PIN_FORMAT_INVALID"))
                client.call(config.url,"/change-pin","POST",lease.token,JSONObject().put("old_pin",oldPin).put("new_pin",newPin).toString(),
                    bridgePairing=String(config.pairing), recoveryReference="${card.id}~${card.version}~${card.pinChangedAt}")
                val updated = managedCard(JSONObject(client.call(lease.serverUrl,"/cards/${apiId(card.id)}",token=lease.token)))
                if (updated.id != card.id || updated.ownerId != lease.account.id || updated.version <= card.version || updated.pinChangedAt <= card.pinChangedAt)
                    throw ApiFailure(AppFailure("PIN_CHANGE_PENDING"))
                true
            }
        } finally { if (credentials === previous) forget() }
    }
    private fun bool(json: JSONObject, key: String): Boolean = json.opt(key) as? Boolean
        ?: throw ApiFailure(AppFailure("BRIDGE_CONTRACT_UNSUPPORTED"))
    private suspend fun call(lease: SessionStore.Lease, config: Credentials, path: String, body: JSONObject? = null, recoveryReference: String? = null) =
        client.call(config.url, path, if (body == null) "GET" else "POST", lease.token, body?.toString(), bridgePairing = String(config.pairing), recoveryReference = recoveryReference)
    private suspend fun <T> execute(scope: ProjectScope, operation: suspend (SessionStore.Lease, Credentials) -> T): AppResult<T> = mutex.withLock {
        val config = credentials?.takeIf { it.scope == scope } ?: return@withLock AppResult.Failure(AppFailure("BRIDGE_PAIRING_REQUIRED"))
        access.execute(scope, ProjectRole.APPROVER, invalidateUnauthorized = false) { lease ->
            try { operation(lease, config).also { if (credentials !== config) throw ApiFailure(AppFailure("SCOPE_CHANGED")) } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (e: Exception) {
                val code = (e as? ApiFailure)?.failure?.code
                if (code in setOf("PIN_INVALID", "PIN_CHANGE_REQUIRED", "CARD_SESSION_EXPIRED", "CARD_RESET", "CARD_REMOVED", "NO_CARD", "CARD_BLOCKED", "AUTH_INVALID"))
                    update(config, state.value.copy(authenticated = false))
                throw e
            }
        }
    }
    private fun update(config: Credentials, status: BridgeStatus) { if (credentials === config) mutable.value = status }
    override fun forget() {
        authenticationEpoch.incrementAndGet()
        credentials?.pairing?.fill('\u0000'); credentials = null; mutable.value = BridgeStatus()
    }
    override fun retain(scope: ProjectScope?) { if (credentials?.scope != scope) forget() }
    override fun invalidateAuthentication() { authenticationEpoch.incrementAndGet(); mutable.value = mutable.value.copy(authenticated = false) }
}
