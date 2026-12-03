package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PulseDao {
    @Query("SELECT * FROM optimization_records ORDER BY timestamp DESC LIMIT 50")
    fun observeRecords(): Flow<List<OptimizationRecordEntity>>

    @Query("SELECT COALESCE(SUM(bytesFreed), 0) FROM optimization_records")
    fun observeTotalBytesFreed(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: OptimizationRecordEntity)

    @Query("DELETE FROM optimization_records")
    suspend fun clearRecords()

    @Query("SELECT * FROM scanned_folders ORDER BY lastScannedAt DESC")
    fun observeFolders(): Flow<List<ScannedFolderEntity>>

    @Query("SELECT * FROM scanned_folders ORDER BY lastScannedAt DESC")
    suspend fun getFoldersOnce(): List<ScannedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: ScannedFolderEntity)

    @Query("DELETE FROM scanned_folders WHERE treeUri = :treeUri")
    suspend fun deleteFolder(treeUri: String)

    @Query("SELECT * FROM recovery_steps WHERE buildFingerprint = :fingerprint")
    fun observeRecoverySteps(fingerprint: String): Flow<List<RecoveryStepEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecoveryStep(step: RecoveryStepEntity)
}
