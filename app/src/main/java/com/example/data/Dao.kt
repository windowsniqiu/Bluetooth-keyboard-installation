package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM shortcuts ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ShortcutEntity>>

    @Query("SELECT COUNT(*) FROM shortcuts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShortcutEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ShortcutEntity): Long

    @Query("DELETE FROM shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM shortcuts")
    suspend fun deleteAll()
}

@Dao
interface MacroScriptDao {
    @Transaction
    @Query("SELECT * FROM macro_scripts ORDER BY updatedAt DESC, id DESC")
    fun observeAllWithSteps(): Flow<List<MacroScriptWithSteps>>

    @Query("SELECT COUNT(*) FROM macro_scripts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScript(script: MacroScriptEntity): Long

    @Update
    suspend fun updateScript(script: MacroScriptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<MacroStepEntity>)

    @Query("DELETE FROM macro_steps WHERE scriptId = :scriptId")
    suspend fun deleteStepsForScript(scriptId: Long)

    @Query("UPDATE macro_scripts SET speedMultiplier = :speed WHERE id = :scriptId")
    suspend fun updateSpeedMultiplier(scriptId: Long, speed: Float)

    @Query("UPDATE macro_steps SET pauseBefore = :pauseBefore WHERE id = :stepId")
    suspend fun updateStepPauseBefore(stepId: Long, pauseBefore: Boolean)

    @Query("DELETE FROM macro_scripts WHERE id = :scriptId")
    suspend fun deleteScriptById(scriptId: Long)

    @Query("DELETE FROM macro_steps")
    suspend fun deleteAllSteps()

    @Query("DELETE FROM macro_scripts")
    suspend fun deleteAllScripts()

    @Transaction
    suspend fun saveScriptWithSteps(
        script: MacroScriptEntity,
        steps: List<MacroStepEntity>
    ): Long {
        val now = System.currentTimeMillis()
        val scriptId = if (script.id == 0L) {
            insertScript(script.copy(createdAt = now, updatedAt = now))
        } else {
            updateScript(script.copy(updatedAt = now))
            deleteStepsForScript(script.id)
            script.id
        }
        val normalizedSteps = steps.mapIndexed { index, step ->
            step.copy(
                id = 0L,
                scriptId = scriptId,
                stepOrder = index
            )
        }
        if (normalizedSteps.isNotEmpty()) {
            insertSteps(normalizedSteps)
        }
        return scriptId
    }
}

@Dao
interface CustomPadDao {
    @Query("SELECT * FROM custom_pads ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<CustomPadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CustomPadEntity): Long

    @Query("DELETE FROM custom_pads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM custom_pads")
    suspend fun deleteAll()
}

@Dao
interface AiApiProfileDao {
    @Query("SELECT * FROM ai_api_profiles ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<AiApiProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: AiApiProfileEntity): Long

    @Query("DELETE FROM ai_api_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM ai_api_profiles")
    suspend fun deleteAll()
}

@Dao
interface AiChatMessageDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY id ASC")
    fun observeAll(): Flow<List<AiChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AiChatMessageEntity): Long

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAll()
}
