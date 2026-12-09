package com.example.smartcard.ui.receipts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class ReceiptState(val scope: AccountScope? = null, val project: ProjectScope? = null,
    val archived: Boolean = false, val loading: Boolean = false, val busy: Boolean = false,
    val bridge: BridgeStatus = BridgeStatus(), val snapshot: NativeCardSnapshot? = null,
    val archives: List<ArchivedReceipt> = emptyList(), val nextOffset: Int? = null,
    val error: AppFailure? = null, val archivedCount: Int? = null)
data class ArchiveConfirmation(val scope: AccountScope, val project: ProjectScope, val epoch: Long, val snapshot: NativeCardSnapshot)

class ReceiptViewModel(startArchived: Boolean, private val auth: AuthRepository, private val projects: ProjectRepository,
    private val personal: PersonalRepository, private val bridge: CardBridgeRepository, suppliedScope: CoroutineScope? = null) : ViewModel() {
    private val work = suppliedScope ?: viewModelScope
    private val mutable = MutableStateFlow(ReceiptState(archived = startArchived))
    val state = mutable.asStateFlow()
    private var operation: Job? = null
    init {
        work.launch {
            combine(auth.state, projects.state, bridge.state) { a, p, b -> Triple(a.session, p, b) }.collect { (session, p, b) ->
                val scope = session?.let { AccountScope(it.generation, it.account.id) }
                val project = session?.takeIf { p.generation == it.generation && p.selected?.id?.let { id -> it.account.hasRole(id, ProjectRole.APPROVER) } == true }
                    ?.let { ProjectScope(it.generation, p.selected!!.id) }
                val old = mutable.value
                val identityChanged = old.scope != scope || old.project != project || old.bridge.connectionEpoch != b.connectionEpoch || old.bridge.cardId != b.cardId || old.bridge.ownerId != b.ownerId
                // PIN authentication may change while a bound operation is running. Identity changes cancel it.
                if (identityChanged) {
                    operation?.cancel()
                    mutable.value = ReceiptState(scope, project, old.archived, bridge = b,
                        archives = if (old.scope == scope) old.archives else emptyList(), nextOffset = if (old.scope == scope) old.nextOffset else null)
                    refresh()
                } else mutable.update { it.copy(bridge = b, snapshot = if (b.authenticated) it.snapshot else null) }
            }
        }
    }
    fun tab(archived: Boolean) {
        if (mutable.value.busy || mutable.value.loading) return
        mutable.update { it.copy(archived = archived, error = null, archivedCount = null) }; refresh()
    }
    fun refresh() {
        val s = mutable.value; val scope = s.scope ?: return
        if (s.busy) return
        operation?.cancel(); mutable.update { it.copy(loading = true, error = null) }
        operation = work.launch {
            try {
                if (s.archived) {
                    val page = personal.receipts(scope, null, 0).data()
                    update(scope) { it.copy(archives = page.items, nextOffset = next(page), loading = false) }
                } else {
                    val project = s.project ?: throw ReceiptFailure(AppFailure("CARD_PROJECT_REQUIRED"))
                    if (!s.bridge.authenticated || s.bridge.ownerId != scope.accountId) throw ReceiptFailure(AppFailure("CARD_SESSION_EXPIRED"))
                    val card = bridge.snapshot(project).data()
                    update(scope) { it.copy(snapshot = card, loading = false) }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: ReceiptFailure) { update(scope) { it.copy(loading = false, error = failure.failure) } }
        }
    }
    fun authenticate(pin: String, expected: BridgeStatus) {
        val s = mutable.value; val scope = s.scope ?: return; val project = s.project ?: return
        if (s.busy || s.loading || bridge.state.value != expected || expected.ownerId != scope.accountId || expected.pinRetries == 0) return
        mutable.update { it.copy(busy = true, error = null) }
        operation = work.launch {
            try {
                bridge.verifyPin(project, pin).data()
                val card = bridge.snapshot(project).data()
                update(scope) { it.copy(busy = false, snapshot = card) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: ReceiptFailure) { update(scope) { it.copy(busy = false, error = failure.failure) } }
        }
    }
    fun confirmation(): ArchiveConfirmation? {
        val s = mutable.value; val scope = s.scope ?: return null; val project = s.project ?: return null; val card = s.snapshot ?: return null
        if (s.busy || s.loading || s.archived || card.receiptCount == 0 || !s.bridge.authenticated || s.bridge.cardId != card.cardId || s.bridge.ownerId != scope.accountId) return null
        return ArchiveConfirmation(scope, project, s.bridge.connectionEpoch, card)
    }
    fun archive(expected: ArchiveConfirmation) {
        if (expected != confirmation()) return
        mutable.update { it.copy(busy = true, error = null, archivedCount = null) }
        operation = work.launch {
            try {
                val fresh = bridge.snapshot(expected.project).data()
                if (fresh != expected.snapshot) {
                    update(expected.scope) { it.copy(snapshot = fresh, busy = false, error = AppFailure("RECEIPTS_CHANGED")) }; return@launch
                }
                val connection = bridge.state.value
                if (mutable.value.scope != expected.scope || mutable.value.project != expected.project || connection.connectionEpoch != expected.epoch ||
                    !connection.authenticated || connection.cardId != fresh.cardId || connection.ownerId != expected.scope.accountId)
                    throw ReceiptFailure(AppFailure("SCOPE_CHANGED"))
                val count = bridge.archive(expected.project).data() // Bridge archives verified evidence before issuing card ACK.
                val after = bridge.snapshot(expected.project).data()
                update(expected.scope) { it.copy(busy = false, snapshot = after, archivedCount = count) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: ReceiptFailure) { update(expected.scope) { it.copy(busy = false, snapshot = null, error = failure.failure) } }
        }
    }
    fun more() {
        val s = mutable.value; val scope = s.scope ?: return; val offset = s.nextOffset ?: return
        if (s.busy || s.loading || !s.archived) return
        mutable.update { it.copy(loading = true) }
        operation = work.launch {
            try {
                val page = personal.receipts(scope, null, offset).data()
                update(scope) { it.copy(loading = false, archives = (it.archives + page.items).distinctBy { r -> r.id }, nextOffset = next(page)) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: ReceiptFailure) { update(scope) { it.copy(loading = false, error = failure.failure) } }
        }
    }
    private fun next(page: ReceiptPage): Int? {
        val end = page.offset + page.items.size
        if (page.offset < 0 || end > page.total || page.items.isEmpty() && end < page.total) throw ReceiptFailure(AppFailure("INVALID_RESPONSE"))
        return end.takeIf { it < page.total }
    }
    private fun update(scope: AccountScope, transform: (ReceiptState) -> ReceiptState) { mutable.update { if (it.scope == scope) transform(it) else it } }
}
private class ReceiptFailure(val failure: AppFailure) : Exception()
private fun <T> AppResult<T>.data(): T = when (this) { is AppResult.Success -> value; is AppResult.Failure -> throw ReceiptFailure(error) }
