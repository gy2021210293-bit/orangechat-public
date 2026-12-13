package me.rerere.rikkahub.data.memory.v1.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryUserProfileDao {
    @Query("SELECT * FROM memory_user_profiles WHERE owner_id = :ownerId")
    suspend fun get(ownerId: String): MemoryUserProfileEntity?

    @Query("SELECT * FROM memory_user_profiles WHERE owner_id = :ownerId")
    fun getFlow(ownerId: String): Flow<MemoryUserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: MemoryUserProfileEntity)
}
