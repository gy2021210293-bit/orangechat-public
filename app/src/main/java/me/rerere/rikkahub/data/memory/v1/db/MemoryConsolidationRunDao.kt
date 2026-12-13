package me.rerere.rikkahub.data.memory.v1.db

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryConsolidationRunDao {
    @Query("SELECT * FROM memory_consolidation_runs WHERE owner_type = :ownerType AND owner_id = :ownerId AND status = 'FAILED' ORDER BY memory_date DESC LIMIT 30")
    fun getFailedRunsFlow(ownerType: String, ownerId: String): Flow<List<MemoryConsolidationRunEntity>>
}
