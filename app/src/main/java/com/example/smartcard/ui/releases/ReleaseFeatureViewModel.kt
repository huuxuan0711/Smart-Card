package com.example.smartcard.ui.releases

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcard.data.local.*
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class DraftFields(val artifact: String? = null, val environment: String? = null, val device: String? = null,
    val approvers: List<String> = emptyList(), val reason: String = "")
data class UploadInfo(val name: String, val size: Long, val sha256: String)
data class ReleaseScreenState(val scope: ProjectScope? = null, val account: Account? = null,
    val loading: Boolean = true, val busy: Boolean = false, val error: AppFailure? = null,
    val catalog: ReleaseCatalog? = null, val artifacts: List<Artifact> = emptyList(), val requests: List<ReleaseRequest> = emptyList(),
    val detail: ReleaseRequest? = null, val draft: DraftFields = DraftFields(), val filter: String = "all", val query: String = "",
    val savedId: String? = null, val upload: UploadInfo? = null, val uploaded: Artifact? = null,
    val uncertain: Boolean = false, val conflict: Boolean = false) {
    val developer get() = scope?.let { account?.hasRole(it.projectId, ProjectRole.DEVELOPER) } == true
    val editable get() = !loading && !busy && !uncertain && !conflict && catalog != null && developer && (detail == null || ReleaseActions.editable(detail, account!!))
    val visibleRequests get() = requests.filter { row ->
        (filter != "mine" || row.requesterId == account?.id) &&
        (filter != "pending" || row.status in setOf("PENDING_APPROVAL", "PARTIALLY_APPROVED") && account?.id in row.approverIds &&
            account?.hasRole(row.projectId, ProjectRole.APPROVER) == true) &&
        (query.isBlank() || listOf(row.releaseId, row.reason, row.status).any { it.contains(query, true) })
    }
    val visibleArtifacts get() = artifacts.filter { query.isBlank() || listOf(it.packageName, it.versionName, it.versionCode, it.sha256).any { value -> value.contains(query, true) } }
}

/** One instance per Fragment destination; no token or Activity reference enters UI state. */
class ReleaseFeatureViewModel(private val route: String, private val requestId: String?, private val auth: AuthRepository,
    private val projects: ProjectRepository, private val inventory: InventoryRepository,
    private val releases: ReleaseRepository, private val files: ApkFiles) : ViewModel() {
    private val mutable = MutableStateFlow(ReleaseScreenState())
    val state = mutable.asStateFlow()
    private var load: Job? = null
    private var operation: Job? = null
    private var staged: StagedApk? = null
    private var fingerprint: String? = null
    private var key = ""
    private var retry: (() -> Unit)? = null
    private var initializedForm = false
    init {
        viewModelScope.launch {
            combine(auth.state, projects.state) { auth, project ->
                val session = auth.session
                val selected = project.selected
                if (session != null && selected != null && project.generation == session.generation && session.account.canRead(selected.id))
                    ProjectScope(session.generation, selected.id) to session.account else null
            }.distinctUntilChanged().collect { context ->
                load?.cancel(); operation?.cancel(); staged?.file?.delete(); staged = null
                initializedForm = false; fingerprint = null; retry = null
                mutable.value = ReleaseScreenState(scope = context?.first, account = context?.second, loading = context != null)
                if (context != null) refresh()
            }
        }
    }
    fun query(value: String) { mutable.update { it.copy(query = value) } }
    fun filter(value: String) { mutable.update { it.copy(filter = value) } }
    fun reason(value: String) { if (state.value.editable) mutable.update { it.copy(draft = it.draft.copy(reason = value), error = null) } }
    fun choose(kind: String, ids: List<String>) {
        if (!state.value.editable) return
        mutable.update { old ->
            val draft = when (kind) {
                "artifact" -> old.draft.copy(artifact = ids.singleOrNull())
                "environment" -> if (old.draft.environment == ids.singleOrNull()) old.draft else old.draft.copy(environment = ids.singleOrNull(), device = null, approvers = emptyList())
                "device" -> old.draft.copy(device = ids.singleOrNull())
                "approvers" -> old.draft.copy(approvers = ids.distinct())
                else -> old.draft
            }
            old.copy(draft = draft, error = null)
        }
    }
    fun refresh() {
        val scope = state.value.scope ?: return
        if (state.value.busy || state.value.uncertain) return
        load?.cancel()
        load = viewModelScope.launch {
            mutable.update { it.copy(loading = true, error = null, conflict = false) }
            try {
                when (route) {
                    "artifacts" -> {
                        val rows = inventory.artifacts(scope).valueOrThrow()
                        update(scope) { it.copy(artifacts = rows, loading = false) }
                    }
                    "requests" -> {
                        val rows = releases.list(scope).valueOrThrow()
                        val apks = inventory.artifacts(scope).valueOrThrow()
                        update(scope) { it.copy(requests = rows, artifacts = apks, loading = false) }
                    }
                    "request_form", "request_detail" -> {
                        val catalog = inventory.catalog(scope).valueOrThrow()
                        val detail = requestId?.let { releases.detail(scope, it).valueOrThrow() }
                        if (route == "request_detail" && detail == null) throw LoadFailure(AppFailure("NOT_FOUND", 404))
                        update(scope) { old ->
                            val draft = if (route == "request_form" && !initializedForm && detail != null) DraftFields(detail.artifactId, detail.environmentId, detail.deviceId, detail.approverIds, detail.reason) else old.draft
                            old.copy(catalog = catalog, artifacts = catalog.artifacts, detail = detail, draft = draft, loading = false)
                        }
                        initializedForm = true
                    }
                    else -> update(scope) { it.copy(loading = false) }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: LoadFailure) { update(scope) { it.copy(loading = false, error = error.failure, catalog = null, detail = null, requests = emptyList(), artifacts = emptyList()) } }
        }
    }
    fun reload() {
        if (state.value.uncertain) { retry?.invoke(); return }
        initializedForm = false; fingerprint = null
        refresh()
    }
    fun save() {
        val s = state.value; val scope = s.scope ?: return; val catalog = s.catalog ?: return
        if (!s.developer || s.busy || s.loading || s.conflict || (s.detail != null && !ReleaseActions.editable(s.detail, s.account!!))) return
        val draft = s.draft
        val error = when {
            catalog.artifacts.none { it.id == draft.artifact } -> "FORM_ARTIFACT"
            catalog.environments.none { it.id == draft.environment } -> "FORM_ENVIRONMENT"
            catalog.devices.none { it.id == draft.device && it.environmentId == draft.environment } -> "FORM_DEVICE"
            draft.approvers.size != catalog.requiredApprovals[draft.environment] || draft.approvers.any { id ->
                id == s.account?.id || catalog.members.none { it.id == id && ProjectRole.APPROVER in it.roles }
            } -> "FORM_APPROVERS"
            draft.reason.trim().isEmpty() || draft.reason.trim().length > 4096 -> "FORM_REASON"
            else -> null
        }
        if (error != null) { mutable.update { it.copy(error = AppFailure(error)) }; return }
        val body = ReleaseDraft(scope.projectId, draft.artifact!!, draft.environment!!, draft.device!!, draft.approvers, draft.reason.trim())
        mutate("save:$body:${s.detail?.id}:${s.detail?.revision}", { save() }, {
            releases.save(scope, body, s.detail?.id, s.detail?.revision, it)
        }) { row, old -> old.copy(detail = row, savedId = row.id) }
    }
    fun consumedNavigation() { mutable.update { it.copy(savedId = null) } }
    fun act(action: String, reason: String? = null) {
        val s = state.value; val scope = s.scope ?: return; val row = s.detail ?: return; val account = s.account ?: return
        if (s.busy || s.loading || s.conflict) return
        val allowed = when (action) {
            "submit" -> ReleaseActions.submittable(row, account) && s.catalog?.frozen == false
            "withdraw" -> ReleaseActions.withdrawable(row, account)
            "reject" -> ReleaseActions.rejectable(row, account) && !reason.isNullOrBlank() && reason.trim().length <= 4096
            "resubmit" -> ReleaseActions.resubmittable(row, account) && s.catalog?.frozen == false
            else -> false
        }
        if (!allowed) { mutable.update { it.copy(error = AppFailure("FORBIDDEN", 403)) }; return }
        mutate("$action:${row.id}:${row.revision}:${reason?.trim()}", { act(action, reason) }, {
            releases.act(scope, row.id, row.revision, action, reason?.trim(), it)
        }) { result, old -> old.copy(detail = result) }
    }
    fun selectUpload(uri: Uri) {
        val s = state.value
        if (!s.developer || s.busy || s.uncertain) return
        operation = viewModelScope.launch {
            staged?.file?.delete(); staged = null; fingerprint = null
            mutable.update { it.copy(busy = true, error = null, upload = null, uploaded = null) }
            try {
                val selected = files.stage(uri)
                if (state.value.scope != s.scope) { selected.file.delete(); return@launch }
                staged = selected
                mutable.update { it.copy(upload = UploadInfo(selected.name, selected.size, selected.sha256)) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { mutable.update { it.copy(error = AppFailure(if (error is ApkFiles.ApkTooLarge) "APK_TOO_LARGE" else "FILE_UNREADABLE")) } }
            finally { if (state.value.scope == s.scope) mutable.update { it.copy(busy = false) } }
        }
    }
    fun upload() {
        val s = state.value; val scope = s.scope ?: return; val selected = staged ?: return
        if (!s.developer || s.busy || s.loading || s.uploaded != null) return
        mutate("upload:${selected.sha256}", { upload() }, { inventory.upload(scope, selected.file, selected.sha256, it) }) { result, old ->
            staged?.file?.delete(); staged = null
            old.copy(uploaded = result)
        }
    }
    private fun <T> mutate(signature: String, retryAction: () -> Unit, call: suspend (String) -> AppResult<T>, success: (T, ReleaseScreenState) -> ReleaseScreenState) {
        val scope = state.value.scope ?: return
        if (fingerprint != signature) { fingerprint = signature; key = UUID.randomUUID().toString() }
        retry = retryAction
        mutable.update { it.copy(busy = true, error = null) }
        operation = viewModelScope.launch {
            when (val result = call(key)) {
                is AppResult.Success -> {
                    update(scope) { success(result.value, it).copy(busy = false, error = null, uncertain = false, conflict = false) }
                    fingerprint = null; retry = null
                }
                is AppResult.Failure -> update(scope) { it.copy(busy = false, error = result.error,
                    catalog = it.catalog?.let { catalog -> if (result.error.code == "PROJECT_FROZEN") catalog.copy(frozen = true) else catalog },
                    uncertain = result.error.code == "NETWORK_ERROR" || (result.error.status ?: 0) >= 500,
                    conflict = result.error.status == 409 && result.error.code !in setOf("APK_POLICY_MISMATCH", "PROJECT_FROZEN")) }
            }
        }
    }
    private fun update(scope: ProjectScope, transform: (ReleaseScreenState) -> ReleaseScreenState) {
        mutable.update { if (it.scope == scope) transform(it) else it }
    }
    override fun onCleared() { staged?.file?.delete(); super.onCleared() }
}
private class LoadFailure(val failure: AppFailure) : Exception()
private fun <T> AppResult<T>.valueOrThrow(): T = when (this) {
    is AppResult.Success -> value
    is AppResult.Failure -> throw LoadFailure(error)
}
