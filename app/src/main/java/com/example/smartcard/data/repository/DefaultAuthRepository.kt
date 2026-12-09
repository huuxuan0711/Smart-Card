package com.example.smartcard.data.repository

import com.example.smartcard.BuildConfig
import com.example.smartcard.core.network.EndpointPolicy
import com.example.smartcard.core.session.*
import com.example.smartcard.core.network.EndpointPreferences
import com.example.smartcard.data.mapper.toDomain
import com.example.smartcard.data.remote.backend.*
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class DefaultAuthRepository(private val api: AccountApi, private val sessions: SessionStore,
                            private val settings: EndpointPreferences) : AuthRepository {
    override val state = sessions.state
    override suspend fun login(serverUrl: String, username: String, password: String): AppResult<AccountSession> {
        val server = EndpointPolicy.normalize(serverUrl, BuildConfig.DEBUG)
            ?: return AppResult.Failure(AppFailure("SERVER_URL_INVALID"))
        val attempt = sessions.beginAttempt()
        return try {
            val login = api.login(server, username.trim(), password)
            val account = api.me(server, login.token).toDomain()
            currentCoroutineContext().ensureActive()
            val session = sessions.establish(attempt, login.token, server, account, login.expiresAt)
                ?: return AppResult.Failure(AppFailure("AUTH_INVALID", 401))
            settings.baseUrl = server
            AppResult.Success(session)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { AppResult.Failure(error.asFailure()) }
    }
    override suspend fun refreshAccount(): AppResult<AccountSession> {
        val lease = sessions.lease() ?: return AppResult.Failure(AppFailure("AUTH_INVALID", 401))
        return try {
            val account = api.me(lease.serverUrl, lease.token).toDomain()
            val updated = sessions.updateAccount(lease, account) ?: return AppResult.Failure(AppFailure("AUTH_INVALID", 401))
            AppResult.Success(updated)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            val failure = error.asFailure()
            if (failure.status == 401) sessions.invalidate(lease.generation, SignOutReason.INVALID)
            AppResult.Failure(failure)
        }
    }
    override suspend fun changePassword(current: String, replacement: String, key: String): AppResult<Unit> {
        val lease = sessions.lease() ?: return AppResult.Failure(AppFailure("AUTH_INVALID",401))
        if (current.isEmpty() || current.length > 1024 || replacement.length !in 10..1024 || replacement == current)
            return AppResult.Failure(AppFailure("PASSWORD_FORMAT_INVALID"))
        return try {
            api.changePassword(lease.serverUrl, lease.token, current, replacement, key)
            currentCoroutineContext().ensureActive()
            if (!sessions.matches(lease)) AppResult.Failure(AppFailure("AUTH_INVALID",401)) else AppResult.Success(Unit)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            val failure=error.asFailure()
            if (failure.status==401) sessions.invalidate(lease.generation,SignOutReason.INVALID)
            AppResult.Failure(failure)
        }
    }
    override suspend fun logout(): AppResult<Unit> {
        val lease = sessions.lease()
        sessions.clear()
        if (lease == null) return AppResult.Success(Unit)
        return try { api.logout(lease.serverUrl, lease.token); AppResult.Success(Unit) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { AppResult.Failure(error.asFailure()) }
    }
}

internal fun Exception.asFailure() = if (this is ApiFailure) failure else AppFailure("INVALID_RESPONSE")
