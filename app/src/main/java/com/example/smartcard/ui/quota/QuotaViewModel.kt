package com.example.smartcard.ui.quota

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcard.core.session.*
import com.example.smartcard.domain.model.*
import com.example.smartcard.domain.repository.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class QuotaState(val scope: AccountScope? = null, val account: Account? = null, val loading: Boolean = true, val loadingMore: Boolean = false,
    val busy: Boolean = false, val dataReady: Boolean = false, val error: AppFailure? = null, val reloadRequired: Boolean = false,
    val directory: QuotaDirectory = QuotaDirectory(emptyList(), emptyMap()), val cardId: String? = null,
    val balance: QuotaBalance? = null, val grants: List<QuotaGrant> = emptyList(), val transactions: List<QuotaTransaction> = emptyList(),
    val detail: QuotaGrant? = null, val nextCursor: String? = null, val grantStatus: String? = null, val ledgerType: String? = null,
    val ledgerStatus: String? = null, val from: Long? = null, val to: Long? = null, val amount: String = "", val reason: String = "", val expiresAt: Long = 0,
    val reconciliation: Boolean = false, val pending: PendingQuota? = null, val saved: QuotaGrant? = null) {
    val selectedCard get() = directory.cards.find { it.id == cardId }
    val canEdit get() = account?.isAdmin == true && dataReady && !loading && !busy && !reloadRequired && pending == null
}

class QuotaViewModel(private val route: String, val admin: Boolean, private val requestedCard: String?, private val grantId: String?,
    private val auth: AuthRepository, private val repository: QuotaRepository, private val operations: QuotaOperations, private val clock: EpochClock) : ViewModel() {
    private val mutable = MutableStateFlow(QuotaState())
    val state = combine(mutable, operations.state) { ui, pending -> ui.copy(pending = if (admin && pending?.mutation?.scope == ui.scope) pending else null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, QuotaState())
    private var load: Job? = null
    private var mutation: Job? = null
    private var revision = 0
    private val cursors = mutableSetOf<String>()
    init {
        viewModelScope.launch { auth.state.map { it.session }.distinctUntilChanged().collect { session ->
            load?.cancel(); mutation?.cancel(); revision++; cursors.clear()
            mutable.value = QuotaState(scope = session?.let { AccountScope(it.generation, it.account.id) }, account = session?.account,
                cardId = requestedCard, expiresAt = clock.seconds() + 86400, loading = session != null)
            if (session != null) refresh()
        } }
    }
    private fun pending() = operations.state.value?.takeIf { it.mutation.scope == mutable.value.scope }
    fun amount(value: String) { if (state.value.canEdit) mutable.update { it.copy(amount = value, error = null) } }
    fun reason(value: String) { if (state.value.canEdit) mutable.update { it.copy(reason = value, error = null) } }
    fun expiry(value: Long) { if (state.value.canEdit) mutable.update { it.copy(expiresAt = value, error = null) } }
    fun chooseCard(id: String?) {
        val current = mutable.value
        if (current.busy || current.loadingMore || route == "admin_grant" && pending() != null) return
        if (id != null && current.directory.cards.none { it.id == id && (route != "admin_grant" || it.status == "ACTIVE") }) return
        if (id == null && (admin || route != "quota_history")) return
        if (current.cardId != id) { mutable.update { it.copy(cardId = id) }; refresh(resetDirectory = false) }
    }
    fun filter(kind: String, value: String?) {
        val current = mutable.value
        if (current.busy) return
        mutable.update { when (kind) {
            "grant" -> it.copy(grantStatus = value)
            "type" -> it.copy(ledgerType = value)
            "status" -> it.copy(ledgerStatus = value)
            else -> it
        } }
        refresh(resetDirectory = false)
    }
    fun dates(from: Long?, to: Long?) {
        if (mutable.value.busy) return
        if (from != null && to != null && from > to) { mutable.update { it.copy(error = AppFailure("QUOTA_DATE_RANGE")) }; return }
        mutable.update { it.copy(from = from, to = to) }; refresh(resetDirectory = false)
    }
    fun refresh(resetDirectory: Boolean = true) {
        val current = mutable.value; val scope = current.scope ?: return
        if (current.busy) return
        load?.cancel(); val version = ++revision; cursors.clear()
        mutable.update { it.copy(loading = true, dataReady = false, loadingMore = false, error = null, reloadRequired = false, nextCursor = null, grants = emptyList(), transactions = emptyList(), detail = null, balance = null) }
        load = viewModelScope.launch {
            try {
                val directory = if (resetDirectory) repository.directory(scope, admin).data() else current.directory
                val eligible = if (route == "admin_grant") directory.cards.filter { it.status == "ACTIVE" } else directory.cards
                val restored = pending()?.mutation
                val desired = if (route == "admin_grant" && restored is QuotaMutation.Create) restored.cardId else current.cardId
                if (desired != null && directory.cards.none { it.id == desired }) throw QuotaFailure(AppFailure("FORBIDDEN", 403))
                if (route == "admin_grant" && restored == null && desired != null && eligible.none { it.id == desired }) throw QuotaFailure(AppFailure("QUOTA_CARD_REQUIRED"))
                val card = if (route == "admin_grant" && restored != null) desired else desired?.takeIf { id -> eligible.any { it.id == id } }
                    ?: if (route == "quota_history" && !admin && desired == null) null else eligible.firstOrNull { it.status == "ACTIVE" }?.id ?: eligible.firstOrNull()?.id
                if (requestedCard != null && route == "quota_claim" && card != requestedCard) throw QuotaFailure(AppFailure("FORBIDDEN", 403))
                update(scope, version) { old -> old.copy(directory = directory, cardId = card,
                    amount = if (route == "admin_grant" && restored is QuotaMutation.Create) restored.draft.amount else old.amount,
                    reason = if (route == "admin_grant" && restored is QuotaMutation.Create) restored.draft.reason else old.reason,
                    expiresAt = if (route == "admin_grant" && restored is QuotaMutation.Create) restored.draft.expiresAt else old.expiresAt) }
                when (route) {
                    "quota_history" -> {
                        if (!admin || card != null) {
                            val page = repository.ledger(scope, admin, LedgerQuery(card, current.ledgerType, current.ledgerStatus, current.from, current.to), null).data()
                            update(scope, version) { it.copy(transactions = page.items, nextCursor = page.nextCursor) }
                        }
                    }
                    "quota_claim" -> {
                        if (card == null || grantId == null) throw QuotaFailure(AppFailure("NOT_FOUND", 404))
                        val row = repository.grant(scope, card, grantId, admin).data()
                        update(scope, version) { it.copy(detail = row) }
                    }
                    else -> {
                        if (card != null) {
                            val balance = repository.balance(scope, card, admin).data()
                            update(scope, version) { it.copy(balance = balance) }
                            if (route != "admin_grant") {
                                val page = repository.grants(scope, card, admin, current.grantStatus, null).data()
                                update(scope, version) { it.copy(grants = page.items, nextCursor = page.nextCursor) }
                            }
                        }
                        if (admin) {
                            val reconciliation = repository.reconciliation(scope).data()
                            update(scope, version) { it.copy(reconciliation = reconciliation) }
                        }
                    }
                }
                update(scope, version) { it.copy(loading = false, dataReady = true) }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: QuotaFailure) { update(scope, version) { it.copy(loading = false, error = failure.failure, grants = emptyList(), transactions = emptyList(), detail = null) } }
        }
    }
    fun more() {
        val current = mutable.value; val scope = current.scope ?: return; val cursor = current.nextCursor ?: return
        if (current.loading || current.loadingMore || current.busy) return
        val version = revision
        mutable.update { it.copy(loadingMore = true, error = null) }
        load = viewModelScope.launch {
            try {
                if (route == "quota_history") {
                    val page = repository.ledger(scope, admin, LedgerQuery(current.cardId, current.ledgerType, current.ledgerStatus, current.from, current.to), cursor).data()
                    validateCursor(cursor, page.nextCursor)
                    update(scope, version) { it.copy(transactions = (it.transactions + page.items).distinctBy { row -> row.id }, nextCursor = page.nextCursor, loadingMore = false) }
                } else {
                    val page = repository.grants(scope, requireNotNull(current.cardId), admin, current.grantStatus, cursor).data()
                    validateCursor(cursor, page.nextCursor)
                    update(scope, version) { it.copy(grants = (it.grants + page.items).distinctBy { row -> row.id }, nextCursor = page.nextCursor, loadingMore = false) }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: QuotaFailure) { update(scope, version) { it.copy(loadingMore = false, error = failure.failure) } }
        }
    }
    private fun validateCursor(cursor: String, next: String?) {
        if (next != null && (next == cursor || next in cursors)) throw QuotaFailure(AppFailure("INVALID_RESPONSE"))
        cursors.add(cursor)
    }
    fun draftForConfirmation(): Pair<AccountScope, GrantDraft>? {
        val s = mutable.value; val scope = s.scope ?: return null
        if (!s.account!!.isAdmin || s.busy || s.loading || !s.dataReady || s.reloadRequired || pending() != null) return null
        val error = when {
            s.selectedCard?.status != "ACTIVE" -> "QUOTA_CARD_REQUIRED"
            !QuotaAmounts.valid(s.amount, true) -> "QUOTA_AMOUNT_INVALID"
            s.reason.trim().isEmpty() || s.reason.trim().length > 4096 -> "FORM_REASON"
            s.expiresAt <= clock.seconds() -> "GRANT_EXPIRED"
            s.balance == null -> "QUOTA_BALANCE_UNAVAILABLE"
            s.reconciliation || s.balance.syncStatus != "SYNCED" -> "QUOTA_RECONCILIATION_REQUIRED"
            else -> null
        }
        if (error != null) { mutable.update { it.copy(error = AppFailure(error)) }; return null }
        return scope to GrantDraft(s.cardId!!, s.amount, s.reason.trim(), s.expiresAt)
    }
    fun create(expectedScope: AccountScope, expectedDraft: GrantDraft) {
        val snapshot = draftForConfirmation() ?: return
        if (snapshot.first != expectedScope || snapshot.second != expectedDraft) { mutable.update { it.copy(error = AppFailure("SCOPE_CHANGED")) }; return }
        mutate { operations.start(QuotaMutation.Create(snapshot.first, snapshot.second)) }
    }
    fun cancel(reason: String, expectedScope: AccountScope, expectedGrant: QuotaGrant) {
        val s = mutable.value; val scope = s.scope ?: return; val row = s.detail ?: return
        if (!admin || s.busy || s.loading || s.reloadRequired || pending() != null) return
        if (s.scope != expectedScope || row != expectedGrant) { mutable.update { it.copy(error = AppFailure("SCOPE_CHANGED")) }; return }
        if (!QuotaRules.cancelable(row, s.account!!, clock.seconds())) { mutable.update { it.copy(error = AppFailure("INVALID_STATE", 409), reloadRequired = true) }; return }
        if (reason.trim().isEmpty() || reason.trim().length > 4096) { mutable.update { it.copy(error = AppFailure("FORM_REASON")) }; return }
        mutate { operations.start(QuotaMutation.Cancel(scope, row, reason.trim())) }
    }
    fun resumePending(expectedKey: String) {
        val s = mutable.value; val scope = s.scope ?: return
        if (!admin || s.busy || pending()?.inFlight != false || pending()?.mutation?.key != expectedKey) return
        mutate { operations.resume(scope) }
    }
    private fun mutate(call: suspend () -> AppResult<QuotaGrant>) {
        val scope = mutable.value.scope ?: return
        mutable.update { it.copy(busy = true, error = null) }
        mutation = viewModelScope.launch {
            when (val result = call()) {
                is AppResult.Success -> mutable.update { if (it.scope == scope) it.copy(busy = false, saved = result.value, detail = if (route == "quota_claim") result.value else it.detail) else it }
                is AppResult.Failure -> mutable.update { if (it.scope == scope) it.copy(busy = false, error = result.error, reloadRequired = result.error.status == 409) else it }
            }
        }
    }
    fun consumeSaved() { mutable.update { it.copy(saved = null) } }
    private fun update(scope: AccountScope, version: Int, transform: (QuotaState) -> QuotaState) { mutable.update { if (it.scope == scope && revision == version) transform(it) else it } }
}
private class QuotaFailure(val failure: AppFailure) : Exception()
private fun <T> AppResult<T>.data(): T = when (this) { is AppResult.Success -> value; is AppResult.Failure -> throw QuotaFailure(error) }
