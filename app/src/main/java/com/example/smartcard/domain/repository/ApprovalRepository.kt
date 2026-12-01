package com.example.smartcard.domain.repository

import com.example.smartcard.domain.model.*

interface ApprovalRepository {
    suspend fun review(scope: ProjectScope, id: String): AppResult<ApprovalReview>
    suspend fun verify(scope: ProjectScope, id: String): AppResult<ReleaseVerification>
    suspend fun cards(scope: ProjectScope): AppResult<List<RegisteredCard>>
    suspend fun challenge(scope: ProjectScope, review: ApprovalReview, card: RegisteredCard,
        comparisonAcknowledged: Boolean, revokeId: String?, reason: String?, key: String): AppResult<DecisionChallenge>
    suspend fun recorded(scope: ProjectScope, challenge: DecisionChallenge): AppResult<RecordedDecision?>
}
interface CardBridgeRepository {
    val state: kotlinx.coroutines.flow.StateFlow<BridgeStatus>
    fun configure(scope: ProjectScope, url: String, pairing: String): AppResult<Unit>
    suspend fun connect(scope: ProjectScope, reader: String): AppResult<BridgeStatus>
    suspend fun verifyPin(scope: ProjectScope, pin: String): AppResult<BridgeStatus>
    suspend fun disconnect(scope: ProjectScope): AppResult<Unit>
    suspend fun sign(scope: ProjectScope, challenge: DecisionChallenge, pin: String): AppResult<Boolean>
    suspend fun changePin(scope: ProjectScope, card: ManagedCard, oldPin: String, newPin: String): AppResult<Boolean> = AppResult.Failure(AppFailure("BRIDGE_CONTRACT_UNSUPPORTED"))
    fun forget()
    fun retain(scope: ProjectScope?)
    fun invalidateAuthentication()
}
