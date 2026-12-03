package com.example.smartcard.ui.approvals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcard.core.session.*
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class ApprovalState(val scope: ProjectScope? = null, val account: Account? = null, val loading: Boolean = true,
    val busy: Boolean = false, val error: AppFailure? = null, val review: ApprovalReview? = null,
    val verification: ReleaseVerification? = null, val cards: List<RegisteredCard> = emptyList(), val cardId: String? = null,
    val acknowledged: Boolean = false, val consent: Boolean = false, val challenge: DecisionChallenge? = null,
    val creationUnknown: Boolean = false, val attempted: Boolean = false, val uncertain: Boolean = false,
    val recorded: RecordedDecision? = null, val expired: Boolean = false, val bridge: BridgeStatus = BridgeStatus(),
    val revocationReason: String = "",
    val nativeCard: NativeCardSnapshot? = null, val nativeGrants: List<NativeQuotaGrant> = emptyList(),
    val enrollment: NativeEnrollment? = null, val enrollmentUsers: List<ManagedUser> = emptyList(), val message: String? = null,
    val nativePhoto: NativeCardPhoto? = null)

/** Signing is an explicit state machine. PIN/pairing never enter StateFlow or saved state. */
class ApprovalViewModel(private val route: String, private val requestId: String?, private val revokeId: String?,
    private val auth: AuthRepository, private val projects: ProjectRepository, private val approvals: ApprovalRepository,
    private val bridge: CardBridgeRepository, private val reviews: ComparisonReviews, private val pending: PendingDecisions, private val clock: EpochClock,
    private val photos: com.example.smartcard.data.local.ProfilePhotos? = null) : ViewModel() {
    private val mutable = MutableStateFlow(ApprovalState())
    val state = combine(mutable, bridge.state) { ui, connection -> ui.copy(bridge = connection) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ApprovalState())
    private var operation: Job? = null
    private var expiry: Job? = null
    private var creationKey: String? = null
    private var creationBody: Pair<ApprovalReview, RegisteredCard>? = null
    init {
        viewModelScope.launch { pending.reconciled.collect { resolved ->
            val current=mutable.value;val scope=current.scope;val challenge=current.challenge
            if(scope!=null&&challenge!=null&&(scope.sessionGeneration to challenge.id) in resolved) {
                operation?.cancel();expiry?.cancel();creationKey=null;creationBody=null
                current.review?.let { reviews.acknowledge(scope,it,false) }
                mutable.update { it.copy(busy=false,loading=false,challenge=null,attempted=false,uncertain=false,consent=false,acknowledged=false,expired=false,error=AppFailure("QUOTA_SPEND_RECONCILED")) }
            }
        } }
        viewModelScope.launch { combine(auth.state, projects.state) { auth, project ->
            val session = auth.session; val selected = project.selected
            if (session != null && selected != null && project.generation == session.generation && session.account.canRead(selected.id))
                ProjectScope(session.generation, selected.id) to session.account else null
        }.distinctUntilChanged().collect { context ->
            operation?.cancel(); expiry?.cancel(); creationKey = null; creationBody = null
            val previous = context?.let { pending.find(it.first, requestId, revokeId) }?.takeIf { route == "sign" }
            mutable.value = ApprovalState(scope = context?.first, account = context?.second, loading = context != null,
                challenge = previous, attempted = previous != null, uncertain = previous != null)
            if (context != null) load(restore = previous != null)
        } }
    }
    private fun load(restore: Boolean = false) {
        val current = mutable.value; val scope = current.scope ?: return
        if (current.busy || current.attempted && !restore || current.creationUnknown) return
        operation?.cancel()
        mutable.update { it.copy(loading = true, error = null, challenge = if (restore) current.challenge else null, consent = false,
            expired = if (restore) current.challenge?.expiresAt?.let { it <= clock.seconds() } == true else false) }
        operation = viewModelScope.launch {
            try {
                when (route) {
                    "verification" -> {
                        val result = approvals.verify(scope, requestId ?: throw ApprovalFailure(AppFailure("NOT_FOUND", 404))).data()
                        update(scope) { it.copy(loading = false, verification = result) }
                    }
                    "card", "card_auth", "enrollment" -> {
                        val cards = approvals.cards(scope).data()
                        update(scope) { it.copy(loading = false, cards = cards, cardId = cards.firstOrNull { it.status == "ACTIVE" }?.id) }
                    }
                    else -> {
                        val review = approvals.review(scope, requestId ?: throw ApprovalFailure(AppFailure("NOT_FOUND", 404))).data()
                        val cards = if (route == "sign") approvals.cards(scope).data() else emptyList()
                        update(scope) { it.copy(loading = false, review = review, cards = cards,
                            cardId = current.cardId?.takeIf { id -> cards.any { it.id == id && it.status == "ACTIVE" } } ?: cards.firstOrNull { it.status == "ACTIVE" }?.id,
                            acknowledged = reviews.accepts(scope, review)) }
                    }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: ApprovalFailure) { update(scope) { it.copy(loading = false, review = null, verification = null, error = failure.failure) } }
        }
    }
    fun reload() {
        val s = mutable.value
        if (s.busy) return
        when {
            s.creationUnknown -> prepare()
            s.attempted -> checkRecorded()
            else -> {
                if (route == "comparison") s.review?.let { review -> s.scope?.let { reviews.acknowledge(it, review, false) } }
                creationKey = null; creationBody = null; load()
            }
        }
    }
    fun acknowledge(value: Boolean) {
        val s = mutable.value; val scope = s.scope ?: return; val review = s.review ?: return
        reviews.acknowledge(scope, review, value)
        mutable.update { it.copy(acknowledged = reviews.accepts(scope, review)) }
    }
    fun consent(value: Boolean) { if (!mutable.value.busy && !mutable.value.attempted) mutable.update { it.copy(consent = value) } }
    fun selectCard(id: String) {
        val s = mutable.value
        if (s.busy || s.challenge != null || s.creationUnknown || s.attempted || s.cards.none { it.id == id && it.status == "ACTIVE" }) return
        mutable.update { it.copy(cardId = id) }; creationKey = null; creationBody = null
    }
    fun reason(value: String) { if (!mutable.value.busy && mutable.value.challenge == null && !mutable.value.creationUnknown) mutable.update { it.copy(revocationReason = value) } }
    fun refreshNative() {
        val s = mutable.value; val scope = s.scope ?: return
        if (s.busy || !bridge.state.value.authenticated) return
        work(scope) {
            val snapshot = bridge.snapshot(scope).data()
            val grants = bridge.grants(scope).data()
            update(scope) { it.copy(nativeCard = snapshot, nativeGrants = grants, message = null) }
        }
    }
    private fun nativeAction(message: String, refresh: Boolean = true, block: suspend (ProjectScope) -> Unit) {
        val s = mutable.value; val scope = s.scope ?: return
        if (s.busy || route !in setOf("card", "card_auth", "enrollment")) return
        work(scope) {
            block(scope)
            val snapshot = if (refresh) bridge.snapshot(scope).data() else null
            val grants = if (refresh) bridge.grants(scope).data() else emptyList()
            update(scope) { it.copy(nativeCard = snapshot ?: it.nativeCard, nativeGrants = if (refresh) grants else it.nativeGrants, message = message) }
        }
    }
    fun saveNativeProfile(profile: NativeCardProfile) = nativeAction("profile_saved") { bridge.saveProfile(it, profile).data() }
    fun syncNativeProfile() = nativeAction("profile_synced") { bridge.syncProfile(it).data() }
    fun claimNative(grant: NativeQuotaGrant, pin: String) = nativeAction("grant_received") { bridge.claim(it, grant, pin).data() }
    fun reconcileNative() = nativeAction("quota_reconciled") { bridge.reconcile(it).data() }
    fun archiveNative() = nativeAction("receipts_archived") { bridge.archive(it).data() }
    fun loadNativePhoto() = nativeAction("photo_loaded", refresh = false) { scope ->
        val photo = bridge.photo(scope).data()
        update(scope) { it.copy(nativePhoto = photo) }
    }
    fun uploadNativePhoto(uri: android.net.Uri) = nativeAction("photo_saved", refresh = false) { scope ->
        val bytes = try { requireNotNull(photos).read(uri) } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { throw ApprovalFailure(AppFailure("PHOTO_INVALID")) }
        bridge.savePhoto(scope, bytes).data()
        val photo = bridge.photo(scope).data()
        update(scope) { it.copy(nativePhoto = photo) }
    }
    fun loadEnrollmentUsers() {
        val s = mutable.value; val scope = s.scope ?: return
        if (s.busy || s.account?.isAdmin != true) return
        work(scope) { val users = bridge.enrollmentUsers(scope).data(); update(scope) { it.copy(enrollmentUsers = users) } }
    }
    fun consumeEnrollmentUsers() { mutable.update { it.copy(enrollmentUsers = emptyList()) } }
    fun prepareEnrollment(user: ManagedUser) = nativeAction("enrollment_prepared", refresh = false) { scope ->
        val enrollment = bridge.prepareEnrollment(scope, user).data()
        update(scope) { it.copy(enrollment = enrollment) }
    }
    fun personalize(profile: NativeCardProfile, pin: String) {
        val enrollment = mutable.value.enrollment ?: return
        nativeAction("enrolled", refresh = false) { scope ->
            bridge.personalize(scope, enrollment, profile, pin).data()
            update(scope) { it.copy(enrollment = null, nativeCard = null, nativePhoto = null) }
        }
    }
    fun syncRevocation() = nativeAction("control_synced", refresh = false) { scope ->
        val revoked = bridge.syncRevocation(scope).data()
        if (!revoked) throw ApprovalFailure(AppFailure("CARD_NOT_REVOKED"))
        update(scope) { it.copy(nativeCard = null, nativePhoto = null) }
    }
    fun recoverDecision() {
        val s = mutable.value; val scope = s.scope ?: return; val challenge = s.challenge ?: return
        if (s.busy || !s.attempted || s.recorded != null) return
        work(scope) {
            bridge.complete(scope, challenge).data()
            readRecorded(scope, challenge)
        }
    }
    fun verifyPin(pin: String) {
        val s = mutable.value; val scope = s.scope ?: return
        if (s.busy) return
        work(scope) {
            bridge.verifyPin(scope, pin).data()
            val cards = approvals.cards(scope).data()
            update(scope) { it.copy(cards = cards) }
        }
    }
    fun prepare() {
        val s = mutable.value; val scope = s.scope ?: return; val review = s.review ?: return
        if (s.busy || s.attempted || s.recorded != null || (s.challenge != null && !s.expired)) return
        if (!bridge.state.value.authenticated) { mutable.update { it.copy(error = AppFailure("CARD_SESSION_EXPIRED")) }; return }
        if (revokeId == null && !bridge.state.value.quotaSupported) { mutable.update { it.copy(error = AppFailure("CARD_UPGRADE_REQUIRED")) }; return }
        if (revokeId == null && (!s.acknowledged || !SigningRules.canSign(review, s.account!!))) {
            mutable.update { it.copy(error = AppFailure("COMPARISON_STALE")) }; return
        }
        if (revokeId != null && (s.revocationReason.trim().isEmpty() || s.revocationReason.trim().length > 4096)) {
            mutable.update { it.copy(error = AppFailure("FORM_REASON")) }; return
        }
        if (creationKey == null) creationKey = UUID.randomUUID().toString()
        work(scope) {
            val cards = approvals.cards(scope).data()
            val card = cards.find { it.id == s.cardId && it.status == "ACTIVE" } ?: throw ApprovalFailure(AppFailure("NO_CARD"))
            update(scope) { it.copy(cards = cards) }
            val body = creationBody ?: (review to card).also { creationBody = it }
            when (val result = approvals.challenge(scope, body.first, body.second, s.acknowledged, revokeId, s.revocationReason, creationKey!!)) {
                is AppResult.Failure -> {
                    val unknown = result.error.code == "NETWORK_ERROR" || (result.error.status ?: 0) >= 500
                    if (!unknown) { creationKey = null; creationBody = null }
                    if (result.error.code == "COMPARISON_STALE") reviews.acknowledge(scope, review, false)
                    update(scope) { it.copy(creationUnknown = unknown,
                        acknowledged = if (result.error.code == "COMPARISON_STALE") false else it.acknowledged) }
                    throw ApprovalFailure(result.error)
                }
                is AppResult.Success -> {
                    val challenge = result.value
                    creationKey = null; creationBody = null
                    update(scope) { it.copy(challenge = challenge, creationUnknown = false, consent = false, expired = challenge.expiresAt <= clock.seconds()) }
                    expiry?.cancel()
                    expiry = viewModelScope.launch {
                        delay((challenge.expiresAt - clock.seconds()).coerceAtLeast(0) * 1000)
                        update(scope) { if (it.challenge?.id == challenge.id) it.copy(expired = true, consent = false) else it }
                    }
                }
            }
        }
    }
    fun sign(pin: String) {
        val s = mutable.value; val scope = s.scope ?: return; val challenge = s.challenge ?: return
        if (s.busy || s.attempted || !s.consent || challenge.expiresAt <= clock.seconds()) return
        if (!pin.matches(Regex("[0-9]{6,12}"))) { mutable.update { it.copy(error = AppFailure("PIN_FORMAT_INVALID")) }; return }
        if (!bridge.state.value.authenticated) { mutable.update { it.copy(error = AppFailure("CARD_SESSION_EXPIRED")) }; return }
        mutable.update { it.copy(busy = true, error = null, attempted = true, uncertain = true, consent = false) }
        pending.remember(scope, challenge)
        operation = viewModelScope.launch {
            when (val result = bridge.sign(scope, challenge, pin)) {
                is AppResult.Success -> {
                    if (result.value) readRecorded(scope, challenge)
                    else update(scope) { it.copy(busy = false, error = AppFailure("CARD_SIGNED_BACKEND_REJECTED")) }
                }
                is AppResult.Failure -> {
                    val safeNoSignature = result.error.code in setOf("PIN_INVALID", "PIN_FORMAT_INVALID", "CARD_BLOCKED", "PIN_CHANGE_REQUIRED")
                    if (safeNoSignature) pending.remove(scope, challenge)
                    update(scope) { it.copy(busy = false, error = result.error, attempted = !safeNoSignature, uncertain = !safeNoSignature) }
                }
            }
        }
    }
    fun checkRecorded() {
        val s = mutable.value; val scope = s.scope ?: return; val challenge = s.challenge ?: return
        if (s.busy || !s.attempted) return
        mutable.update { it.copy(busy = true, error = null) }
        operation = viewModelScope.launch { readRecorded(scope, challenge) }
    }
    private suspend fun readRecorded(scope: ProjectScope, challenge: DecisionChallenge) {
        when (val result = approvals.recorded(scope, challenge)) {
            is AppResult.Success -> {
                if (result.value != null) pending.remove(scope, challenge)
                update(scope) { it.copy(busy = false, recorded = result.value, uncertain = result.value == null,
                    error = if (result.value == null) AppFailure("CARD_SIGNED_BACKEND_REJECTED") else null) }
            }
            is AppResult.Failure -> update(scope) { it.copy(busy = false, uncertain = true, error = result.error) }
        }
    }
    private fun work(scope: ProjectScope, block: suspend () -> Unit) {
        mutable.update { it.copy(busy = true, error = null, message = null) }
        operation = viewModelScope.launch {
            try { block() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: ApprovalFailure) { update(scope) { it.copy(error = failure.failure) } }
            finally { update(scope) { it.copy(busy = false) } }
        }
    }
    private fun update(scope: ProjectScope, transform: (ApprovalState) -> ApprovalState) { mutable.update { if (it.scope == scope) transform(it) else it } }
}
private class ApprovalFailure(val failure: AppFailure) : Exception()
private fun <T> AppResult<T>.data(): T = when (this) {
    is AppResult.Success -> value
    is AppResult.Failure -> throw ApprovalFailure(error)
}
