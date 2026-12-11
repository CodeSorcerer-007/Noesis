package com.noesis.privacylens.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "audit_snapshots")
data class AuditSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val capturedAtMillis: Long,
    val visibleAppsCount: Int,
    val sensitiveAppsCount: Int,
    val verifiedSpecialAccessCount: Int,
    val visibilityScopeLabel: String
)

@Entity(
    tableName = "app_snapshot_states",
    foreignKeys = [
        ForeignKey(
            entity = AuditSnapshotEntity::class,
            parentColumns = ["id"],
            childColumns = ["snapshotId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("snapshotId"), Index("packageName")]
)
data class AppSnapshotStateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val snapshotId: Long,
    val packageName: String,
    val encryptedGrantedPerms: String
)

@Entity(tableName = "app_audit_notes")
data class AppAuditNoteEntity(
    @PrimaryKey val packageName: String,
    val encryptedNote: String,
    val updatedAtMillis: Long
)

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_snapshots ORDER BY capturedAtMillis DESC")
    fun observeSnapshots(): Flow<List<AuditSnapshotEntity>>

    @Query("SELECT * FROM audit_snapshots ORDER BY capturedAtMillis DESC LIMIT 2")
    suspend fun getLatestTwoSnapshots(): List<AuditSnapshotEntity>

    @Query("SELECT * FROM app_snapshot_states WHERE snapshotId = :snapshotId")
    suspend fun getStatesForSnapshot(snapshotId: Long): List<AppSnapshotStateEntity>

    @Insert
    suspend fun insertSnapshot(snapshot: AuditSnapshotEntity): Long

    @Insert
    suspend fun insertAppStates(states: List<AppSnapshotStateEntity>)

    @Transaction
    suspend fun insertSnapshotWithStates(
        snapshot: AuditSnapshotEntity,
        statesBuilder: (Long) -> List<AppSnapshotStateEntity>
    ): Long {
        val id = insertSnapshot(snapshot)
        insertAppStates(statesBuilder(id))
        return id
    }

    @Query("DELETE FROM audit_snapshots WHERE capturedAtMillis < :cutoffMillis")
    suspend fun deleteSnapshotsBefore(cutoffMillis: Long)

    @Query("DELETE FROM audit_snapshots")
    suspend fun deleteAllSnapshots()

    @Query("SELECT * FROM app_audit_notes WHERE packageName = :packageName LIMIT 1")
    fun observeNote(packageName: String): Flow<AppAuditNoteEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: AppAuditNoteEntity)

    @Query("DELETE FROM app_audit_notes WHERE packageName = :packageName")
    suspend fun deleteNote(packageName: String)

    @Query("DELETE FROM app_audit_notes")
    suspend fun deleteAllNotes()
}

@Database(
    entities = [AuditSnapshotEntity::class, AppSnapshotStateEntity::class, AppAuditNoteEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AuditDatabase : RoomDatabase() {
    abstract fun auditDao(): AuditDao
}
