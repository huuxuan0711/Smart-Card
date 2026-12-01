package com.example.smartcard.data.repository

import com.example.smartcard.core.session.SessionStore
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.*
import com.example.smartcard.data.remote.backend.*
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Every call is checked both before sending and before returning data to a screen. */
class ProjectAccess(private val sessions: SessionStore, private val projects: ProjectRepository) {
    private fun current(scope: ProjectScope) = sessions.lease()?.takeIf {
        it.generation == scope.sessionGeneration && projects.state.value.generation == scope.sessionGeneration &&
            projects.state.value.selected?.id == scope.projectId && it.account.canRead(scope.projectId)
    }
    fun actor(scope: ProjectScope): Account? = current(scope)?.account
    suspend fun <T> execute(scope: ProjectScope, role: ProjectRole? = null, invalidateUnauthorized: Boolean = true, call: suspend (SessionStore.Lease) -> T): AppResult<T> {
        val lease = current(scope) ?: return AppResult.Failure(AppFailure("SCOPE_CHANGED"))
        if (role != null && !lease.account.hasRole(scope.projectId, role)) return AppResult.Failure(AppFailure("FORBIDDEN", 403))
        return try {
            val data = call(lease)
            currentCoroutineContext().ensureActive()
            if (current(scope) == null) AppResult.Failure(AppFailure("SCOPE_CHANGED")) else AppResult.Success(data)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            val failure = error.asFailure()
            if (invalidateUnauthorized && failure.status == 401) sessions.invalidate(lease.generation, SignOutReason.INVALID)
            AppResult.Failure(if (sessions.matches(lease)) failure else AppFailure("SCOPE_CHANGED"))
        }
    }
}
class DefaultInventoryRepository(private val api: ReleaseApi, private val access: ProjectAccess) : InventoryRepository {
    override suspend fun artifacts(scope: ProjectScope) = access.execute(scope) { lease ->
        api.artifacts(lease.serverUrl, lease.token, scope.projectId).also { require(it.all { row -> row.projectId == scope.projectId }) }
    }
    override suspend fun catalog(scope: ProjectScope) = access.execute(scope) { lease -> api.catalog(lease.serverUrl, lease.token, scope.projectId) }
    override suspend fun upload(scope: ProjectScope, file: File, sha256: String, key: String) = access.execute(scope, ProjectRole.DEVELOPER) { lease ->
        api.upload(lease.serverUrl, lease.token, scope.projectId, file, key).also {
            require(it.projectId == scope.projectId && it.sha256.equals(sha256, true) && it.size == file.length())
        }
    }
}
class DefaultReleaseRepository(private val api: ReleaseApi, private val access: ProjectAccess) : ReleaseRepository {
    override suspend fun list(scope: ProjectScope) = access.execute(scope) { lease ->
        api.list(lease.serverUrl, lease.token, scope.projectId).also { require(it.all { row -> row.projectId == scope.projectId }) }
    }
    override suspend fun detail(scope: ProjectScope, id: String) = access.execute(scope) { lease ->
        api.detail(lease.serverUrl, lease.token, id).also { require(it.projectId == scope.projectId && it.id == id) }
    }
    override suspend fun save(scope: ProjectScope, draft: ReleaseDraft, id: String?, revision: Int?, key: String) = access.execute(scope, ProjectRole.DEVELOPER) { lease ->
        require(draft.projectId == scope.projectId)
        api.save(lease.serverUrl, lease.token, draft, id, revision, key).also { require(it.projectId == scope.projectId && (id == null || it.id == id)) }
    }
    override suspend fun act(scope: ProjectScope, id: String, revision: Int, action: String, reason: String?, key: String) =
        access.execute(scope, when (action) { "submit", "resubmit" -> ProjectRole.DEVELOPER; "reject" -> ProjectRole.APPROVER; else -> null }) { lease ->
            require(action in setOf("submit", "resubmit", "withdraw", "reject"))
            api.act(lease.serverUrl, lease.token, id, revision, action, reason, key).also { require(it.projectId == scope.projectId && it.id == id) }
        }
}
