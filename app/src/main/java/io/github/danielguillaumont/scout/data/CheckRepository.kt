package io.github.danielguillaumont.scout.data

import io.github.danielguillaumont.scout.engine.Analysis
import kotlinx.coroutines.flow.Flow

class CheckRepository(private val dao: CheckDao) {
    fun recent(limit: Int = 20): Flow<List<CheckEntity>> = dao.recent(limit)

    suspend fun save(analysis: Analysis, source: CheckSource, keepText: Boolean): Long =
        dao.insert(
            CheckEntity(
                createdAt = System.currentTimeMillis(),
                source = source.name,
                verdict = analysis.verdict.name,
                score = analysis.score,
                flagIds = analysis.flagIds.joinToString(","),
                hosts = analysis.links.joinToString(",") { it.registrableDomain },
                text = if (keepText) analysis.input else null,
            ),
        )

    suspend fun byId(id: Long): CheckEntity? = dao.byId(id)

    /** Deletes everything and returns what was deleted, so the user can undo. */
    suspend fun deleteAll(): List<CheckEntity> {
        val all = dao.all()
        dao.deleteAll()
        return all
    }

    suspend fun restore(checks: List<CheckEntity>) = dao.insertAll(checks)
}
