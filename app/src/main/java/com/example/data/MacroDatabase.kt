package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "macro_scripts")
data class MacroScriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val mode: String,
    val category: String,
    val loopCount: Int,
    val speedMultiplier: Float,
    val jitterMs: Long,
    val jitterPx: Int,
    val stopCondition: String,
    val stopDurationMinutes: Int,
    val updatedAt: Long,
)

@Entity(
    tableName = "macro_steps",
    foreignKeys = [
        ForeignKey(
            entity = MacroScriptEntity::class,
            parentColumns = ["id"],
            childColumns = ["scriptId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("scriptId")],
)
data class MacroStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val scriptId: Long,
    val orderIndex: Int,
    val actionType: String,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val delayBeforeMs: Long,
    val durationMs: Long,
    val repeatCount: Int,
    val label: String,
)

@Entity(tableName = "combinations")
data class CombinationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val loopCount: Int,
    val globalSpeed: Float,
    val jitterMs: Long,
    val jitterPx: Int,
    val stopCondition: String,
    val stopDurationMinutes: Int,
    val updatedAt: Long,
)

@Entity(
    tableName = "combination_items",
    foreignKeys = [
        ForeignKey(
            entity = CombinationEntity::class,
            parentColumns = ["id"],
            childColumns = ["combinationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MacroScriptEntity::class,
            parentColumns = ["id"],
            childColumns = ["scriptId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("combinationId"), Index("scriptId")],
)
data class CombinationItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val combinationId: Long,
    val scriptId: Long,
    val orderIndex: Int,
    val repeatCount: Int,
    val delayAfterMs: Long,
    val speedMultiplier: Float,
)

@Entity(tableName = "run_logs")
data class RunLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val sourceType: String,
    val loopsCompleted: Int,
    val stepsExecuted: Int,
    val durationMs: Long,
    val status: String,
    val timestamp: Long,
)

@Dao
interface MacroDao {
    @Query("SELECT * FROM macro_scripts ORDER BY updatedAt DESC")
    fun observeScripts(): Flow<List<MacroScriptEntity>>

    @Query("SELECT * FROM macro_steps ORDER BY scriptId ASC, orderIndex ASC")
    fun observeAllSteps(): Flow<List<MacroStepEntity>>

    @Query("SELECT * FROM combinations ORDER BY updatedAt DESC")
    fun observeCombinations(): Flow<List<CombinationEntity>>

    @Query("SELECT * FROM combination_items ORDER BY combinationId ASC, orderIndex ASC")
    fun observeAllCombinationItems(): Flow<List<CombinationItemEntity>>

    @Query("SELECT * FROM run_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRunLogs(): Flow<List<RunLogEntity>>

    @Query("SELECT COUNT(*) FROM macro_scripts")
    suspend fun countScripts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScript(entity: MacroScriptEntity): Long

    @Update
    suspend fun updateScript(entity: MacroScriptEntity)

    @Query("DELETE FROM macro_scripts WHERE id = :id")
    suspend fun deleteScriptById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<MacroStepEntity>)

    @Query("DELETE FROM macro_steps WHERE scriptId = :scriptId")
    suspend fun deleteStepsForScript(scriptId: Long)

    @Transaction
    suspend fun replaceSteps(scriptId: Long, steps: List<MacroStepEntity>) {
        deleteStepsForScript(scriptId)
        if (steps.isNotEmpty()) {
            insertSteps(steps.mapIndexed { idx, s -> s.copy(id = 0L, scriptId = scriptId, orderIndex = idx) })
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCombination(entity: CombinationEntity): Long

    @Update
    suspend fun updateCombination(entity: CombinationEntity)

    @Query("DELETE FROM combinations WHERE id = :id")
    suspend fun deleteCombinationById(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCombinationItems(items: List<CombinationItemEntity>)

    @Query("DELETE FROM combination_items WHERE combinationId = :combinationId")
    suspend fun deleteItemsForCombination(combinationId: Long)

    @Transaction
    suspend fun replaceCombinationItems(combinationId: Long, items: List<CombinationItemEntity>) {
        deleteItemsForCombination(combinationId)
        if (items.isNotEmpty()) {
            insertCombinationItems(
                items.mapIndexed { idx, item ->
                    item.copy(id = 0L, combinationId = combinationId, orderIndex = idx)
                }
            )
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRunLog(entity: RunLogEntity)

    @Query("DELETE FROM run_logs")
    suspend fun clearRunLogs()
}

@Database(
    entities = [
        MacroScriptEntity::class,
        MacroStepEntity::class,
        CombinationEntity::class,
        CombinationItemEntity::class,
        RunLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun macroDao(): MacroDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rok_macro_db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
