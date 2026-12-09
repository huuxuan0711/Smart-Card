package com.example.smartcard.domain.repository

import com.example.smartcard.domain.model.*
import java.io.File

interface InventoryRepository {
    suspend fun artifacts(scope: ProjectScope): AppResult<List<Artifact>>
    suspend fun allArtifacts(scope: ProjectScope): AppResult<List<Artifact>> = artifacts(scope)
    suspend fun archive(scope: ProjectScope, artifact: Artifact, reason: String, key: String, replay: Boolean = false): AppResult<Artifact> = AppResult.Failure(AppFailure("FEATURE_UNSUPPORTED"))
    suspend fun catalog(scope: ProjectScope): AppResult<ReleaseCatalog>
    suspend fun upload(scope: ProjectScope, file: File, sha256: String, key: String): AppResult<Artifact>
    suspend fun uploadWithProgress(scope: ProjectScope, file: File, sha256: String, key: String, progress: (Long, Long) -> Unit): AppResult<Artifact> = upload(scope,file,sha256,key)
}
interface ReleaseRepository {
    suspend fun list(scope: ProjectScope): AppResult<List<ReleaseRequest>>
    suspend fun detail(scope: ProjectScope, id: String): AppResult<ReleaseRequest>
    suspend fun save(scope: ProjectScope, draft: ReleaseDraft, id: String?, revision: Int?, key: String): AppResult<ReleaseRequest>
    suspend fun replaySave(scope: ProjectScope, draft: ReleaseDraft, id: String?, revision: Int?, key: String): AppResult<ReleaseRequest> = save(scope,draft,id,revision,key)
    suspend fun replayAct(scope: ProjectScope, id: String, revision: Int, action: String, reason: String?, key: String): AppResult<ReleaseRequest> = act(scope,id,revision,action,reason,key)
    suspend fun act(scope: ProjectScope, id: String, revision: Int, action: String, reason: String?, key: String): AppResult<ReleaseRequest>
}
