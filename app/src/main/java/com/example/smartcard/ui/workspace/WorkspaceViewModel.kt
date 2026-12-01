package com.example.smartcard.ui.workspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class WorkspaceUiState(val session: AccountSession? = null, val projects: List<Project> = emptyList(),
    val selected: Project? = null, val loading: Boolean = false, val error: AppFailure? = null,
    val signedOutReason: SignOutReason? = null) {
    val scope get() = session?.let { account -> selected?.let { ProjectScope(account.generation, it.id) } }
}

class WorkspaceViewModel(private val auth: AuthRepository, private val projects: ProjectRepository) : ViewModel() {
    private val mutableNotice = MutableStateFlow<AppFailure?>(null)
    val notice = mutableNotice.asStateFlow()
    val state: StateFlow<WorkspaceUiState> = combine(auth.state, projects.state, notice) { account, data, notice ->
        val session = account.session
        val matching = session != null && session.generation == data.generation
        WorkspaceUiState(session, if (matching) data.projects else emptyList(),
            if (matching) data.selected?.takeIf { session!!.account.canRead(it.id) } else null,
            session != null && (!matching || data.loading), if (matching) data.error ?: notice else notice, account.reason)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WorkspaceUiState())
    init {
        viewModelScope.launch { auth.state.map { it.session?.generation }.distinctUntilChanged().collectLatest {
            mutableNotice.value = null
            if (it == null) projects.clear() else projects.refresh()
        } }
    }
    fun select(id: String) = projects.select(id) is AppResult.Success
    fun refresh() { viewModelScope.launch {
        mutableNotice.value = null
        when (val result = auth.refreshAccount()) {
            is AppResult.Success -> projects.refresh()
            is AppResult.Failure -> mutableNotice.value = result.error
        }
    } }
    fun retryProjects() { viewModelScope.launch { projects.refresh() } }
    fun logout() {
        viewModelScope.launch {
            projects.clear()
            mutableNotice.value = (auth.logout() as? AppResult.Failure)?.error
        }
    }
}
