package com.example.smartcard.domain.repository

import com.example.smartcard.domain.model.*
import java.io.File

interface InventoryRepository {
    suspend fun artifacts(scope: ProjectScope): AppResult<List<Artifact>>
    suspend fun catalog(scope: ProjectScope): AppResult<ReleaseCatalog>
    suspend fun upload(scope: ProjectScope, file: File, sha256: String, key: String): AppResult<Artifact>
}
interface ReleaseRepository {
    suspend fun list(scope: ProjectScope): AppResult<List<ReleaseRequest>>
    suspend fun detail(scope: ProjectScope, id: String): AppResult<ReleaseRequest>
    suspend fun save(scope: ProjectScope, draft: ReleaseDraft, id: String?, revision: Int?, key: String): AppResult<ReleaseRequest>
    suspend fun act(scope: ProjectScope, id: String, revision: Int, action: String, reason: String?, key: String): AppResult<ReleaseRequest>
}
