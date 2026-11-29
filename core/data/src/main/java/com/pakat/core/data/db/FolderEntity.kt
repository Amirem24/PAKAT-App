package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * `Folder` / `FolderMembership` from the spec 01 §4.4 local data model:
 * user folders over Provider threads, many-to-many. A smart folder
 * carries its rule inline ([kind] + [ruleText]); a custom folder's
 * membership lives in `folder_memberships`. Deleting a folder deletes
 * only these rows — never a conversation (the Provider is the truth).
 */
@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** "CUSTOM", "SMART_SENDER" or "SMART_SNIPPET" — see FolderRepositoryImpl. */
    val kind: String,
    val ruleText: String? = null,
)

@Entity(
    tableName = "folder_memberships",
    primaryKeys = ["folderId", "threadId"],
)
data class FolderMembershipEntity(
    val folderId: Long,
    val threadId: Long,
)

@Dao
interface FolderDao {

    @Query("SELECT * FROM folders ORDER BY name ASC")
    suspend fun getAll(): List<FolderEntity>

    @Insert
    suspend fun insert(folder: FolderEntity): Long

    @Query("UPDATE folders SET name = :name WHERE id = :folderId")
    suspend fun rename(folderId: Long, name: String): Int

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun delete(folderId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembership(membership: FolderMembershipEntity)

    @Query("DELETE FROM folder_memberships WHERE folderId = :folderId AND threadId = :threadId")
    suspend fun removeMembership(folderId: Long, threadId: Long)

    @Query("DELETE FROM folder_memberships WHERE folderId = :folderId")
    suspend fun clearMemberships(folderId: Long)

    @Query("SELECT threadId FROM folder_memberships WHERE folderId = :folderId")
    suspend fun threadIds(folderId: Long): List<Long>

    @Query("SELECT folderId FROM folder_memberships WHERE threadId = :threadId")
    suspend fun folderIds(threadId: Long): List<Long>
}
