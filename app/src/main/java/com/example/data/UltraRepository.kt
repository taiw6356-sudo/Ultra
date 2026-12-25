package com.example.data

import kotlinx.coroutines.flow.Flow

class UltraRepository(
    private val db: AppDatabase,
    val prefsRepo: PreferencesRepository
) {
    val diagnostics: Flow<List<DiagnosticResultEntity>> = db.diagnosticDao().observeAll()
    val benchmarks: Flow<List<BenchmarkRunEntity>> = db.benchmarkDao().observeRuns()
    val games: Flow<List<GameEntity>> = db.gameDao().observeGames()
    val sessions: Flow<List<PlaySessionEntity>> = db.sessionDao().observeSessions()
    val touchLabRuns: Flow<List<TouchLabRunEntity>> = db.touchLabDao().observeRuns()
    val prefs: Flow<AppPrefs> = prefsRepo.prefs

    suspend fun saveDiagnostic(testId: String, status: String, summary: String) {
        db.diagnosticDao().upsert(
            DiagnosticResultEntity(testId = testId, status = status, summary = summary)
        )
    }

    suspend fun insertBenchmark(run: BenchmarkRunEntity): Long = db.benchmarkDao().insert(run)

    suspend fun insertTouchLabRun(run: TouchLabRunEntity): Long = db.touchLabDao().insert(run)

    suspend fun upsertGame(game: GameEntity) = db.gameDao().upsert(game)

    suspend fun removeGame(pkg: String) = db.gameDao().deleteByPackage(pkg)

    suspend fun getGame(pkg: String): GameEntity? = db.gameDao().getByPackage(pkg)

    suspend fun recordSession(session: PlaySessionEntity) {
        db.sessionDao().insert(session)
        db.gameDao().getByPackage(session.packageName)?.let { g ->
            db.gameDao().update(
                g.copy(
                    lastPlayedAt = session.startedAt,
                    totalPlayMs = g.totalPlayMs + session.durationMs
                )
            )
        }
    }

    suspend fun resetAll() {
        db.diagnosticDao().clearAll()
        db.benchmarkDao().clearAll()
        db.gameDao().clearAll()
        db.sessionDao().clearAll()
        db.touchLabDao().clearAll()
        prefsRepo.clearAll()
    }
}
