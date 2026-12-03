package com.example.smartcard.ui.guide

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.AuthRepository
import com.example.smartcard.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.*

internal data class FlowGuideState(val pages: List<FlowPage>, val index: Int, val account: Account?, val projectId: String?)

class FlowGuideViewModel(private val saved: SavedStateHandle, auth: AuthRepository, projects: ProjectRepository) : ViewModel() {
    init {
        if (!saved.contains("section")) saved["section"] = FlowGuideContent.publicPages.getOrNull(saved.get<Int>("page") ?: 0)?.section?.name ?: FlowSection.OVERVIEW.name
    }
    private val section = saved.getStateFlow("section", FlowSection.OVERVIEW.name)
    internal val state = combine(auth.state, projects.state, section, ::render)
        .stateIn(viewModelScope, SharingStarted.Eagerly, render(auth.state.value, projects.state.value, section.value))
    private fun render(auth: AuthState, projects: ProjectState, selected: String): FlowGuideState {
        val session = auth.session
        val project = projects.selected?.id?.takeIf { session != null && projects.generation == session.generation && session.account.canRead(it) }
        val pages = FlowGuideContent.forAccount(session?.account, project)
        return FlowGuideState(pages, pages.indexOfFirst { it.section.name == selected }.coerceAtLeast(0), session?.account, project)
    }
    internal fun select(section: FlowSection) { if (state.value.pages.any { it.section == section }) saved["section"] = section.name }
    fun move(delta: Int) {
        val current = state.value
        select(current.pages[(current.index + delta).coerceIn(0, current.pages.lastIndex)].section)
    }
}
