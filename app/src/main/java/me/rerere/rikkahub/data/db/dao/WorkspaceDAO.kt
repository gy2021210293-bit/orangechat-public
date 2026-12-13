/*
 * 橘瓣 OrangeChat
 * 衍生自 RikkaHub (https://github.com/rikkahub/rikkahub)，原作者 RE
 * 本项目基于 GNU AGPL v3 开源，详见根目录 LICENSE 文件
 */

package me.rerere.rikkahub.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import me.rerere.rikkahub.utils.JsonInstant
import kotlinx.coroutines.flow.Flow
import me.rerere.rikkahub.data.db.entity.WorkspaceEntity

@Dao
interface WorkspaceDAO {
    @Transaction
    suspend fun addStorageMount(id: String, path: String) {
        val workspace = getById(id) ?: error("Workspace not found: $id")
        updateStorageMounts(id, JsonInstant.encodeToString((workspace.storageMountPaths() + path).distinct()))
    }

    @Transaction
    suspend fun removeStorageMount(id: String, path: String) {
        val workspace = getById(id) ?: error("Workspace not found: $id")
        updateStorageMounts(id, JsonInstant.encodeToString(workspace.storageMountPaths() - path))
    }

    @Query("UPDATE workspaces SET storage_mounts = :paths WHERE id = :id")
    suspend fun updateStorageMounts(id: String, paths: String)

    @Query("UPDATE workspaces SET name = :name, updated_at = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, name: String, updatedAt: Long): Int

    @Transaction
    suspend fun setToolApproval(id: String, name: String, needsApproval: Boolean, updatedAt: Long): Boolean {
        val workspace = getById(id) ?: return false
        val overrides = workspace.toolApprovalOverrides() + (name to needsApproval)
        return updateToolApprovals(id, JsonInstant.encodeToString(overrides), updatedAt) > 0
    }

    @Query("UPDATE workspaces SET tool_approvals = :approvals, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateToolApprovals(id: String, approvals: String, updatedAt: Long): Int

    @Query("SELECT * FROM workspaces ORDER BY updated_at DESC")
    fun listFlow(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces WHERE id = :id")
    suspend fun getById(id: String): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(workspace: WorkspaceEntity)

    @Query("SELECT * FROM workspaces")
    suspend fun getAll(): List<WorkspaceEntity>

    @Query("UPDATE workspaces SET shell_status = :shellStatus, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateShellStatus(id: String, shellStatus: String, updatedAt: Long): Int

    @Query("UPDATE workspaces SET shell_compatibility_mode = :enabled WHERE id = :id")
    suspend fun setShellCompatibilityMode(id: String, enabled: Boolean)

    @Query("DELETE FROM workspaces WHERE id = :id")
    suspend fun deleteById(id: String): Int
}