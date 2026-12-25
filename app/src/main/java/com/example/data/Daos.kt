package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DiagnosticDao {
    @Query("SELECT * FROM diagnostic_results")
    fun observeAll(): Flow<List<DiagnosticResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(result: DiagnosticResultEntity)

    @Query("DELETE FROM diagnostic_results")
    suspend fun clearAll()
}

@Dao
interface BenchmarkDao {
    @Query("SELECT * FROM benchmark_runs ORDER BY timestamp DESC LIMIT 50")
    fun observeRuns(): Flow<List<BenchmarkRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(run: BenchmarkRunEntity): Long

    @Query("DELETE FROM benchmark_runs")
    suspend fun clearAll()
}

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY addedAt DESC")
    fun observeGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): GameEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(game: GameEntity)

    @Update
    suspend fun update(game: GameEntity)

    @Delete
    suspend fun delete(game: GameEntity)

    @Query("DELETE FROM games WHERE packageName = :pkg")
    suspend fun deleteByPackage(pkg: String)

    @Query("DELETE FROM games")
    suspend fun clearAll()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM play_sessions ORDER BY startedAt DESC LIMIT 100")
    fun observeSessions(): Flow<List<PlaySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: PlaySessionEntity): Long

    @Query("DELETE FROM play_sessions")
    suspend fun clearAll()
}

@Dao
interface TouchLabDao {
    @Query("SELECT * FROM touch_lab_runs ORDER BY timestamp DESC LIMIT 50")
    fun observeRuns(): Flow<List<TouchLabRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(run: TouchLabRunEntity): Long

    @Query("DELETE FROM touch_lab_runs")
    suspend fun clearAll()
}
