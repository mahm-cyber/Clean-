package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "optimization_records")
data class OptimizationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val actionType: String,
    val title: String,
    val detail: String,
    val bytesFreed: Long = 0L,
    val itemsCleaned: Int = 0,
    val responsivenessScore: Int? = null,
    val osVersion: String
)

@Entity(tableName = "scanned_folders")
data class ScannedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val lastScannedAt: Long = System.currentTimeMillis(),
    val lastJunkBytes: Long = 0L,
    val lastJunkCount: Int = 0
)

@Entity(tableName = "recovery_steps")
data class RecoveryStepEntity(
    @PrimaryKey val stepKey: String,
    val buildFingerprint: String,
    val stepId: String,
    val isCompleted: Boolean = false,
    val completedAt: Long = 0L
)
