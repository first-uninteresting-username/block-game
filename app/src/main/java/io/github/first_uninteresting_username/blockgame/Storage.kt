package io.github.first_uninteresting_username.blockgame

import android.content.Context
import android.util.AtomicFile
import androidx.core.content.edit
import io.github.first_uninteresting_username.blockgame.game.GameState
import io.github.first_uninteresting_username.blockgame.game.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class Stats(
    val bestScore: Int = 0,
    val gamesPlayed: Int = 0,
    val bestStreak: Int = 0,
    val mostLinesAtOnce: Int = 0,
    val totalLines: Int = 0,
) {
    /** Fold a finished game into the totals. */
    fun record(game: GameState) = Stats(
        bestScore = maxOf(bestScore, game.score),
        gamesPlayed = gamesPlayed + 1,
        bestStreak = maxOf(bestStreak, game.bestStreak),
        mostLinesAtOnce = maxOf(mostLinesAtOnce, game.mostLinesAtOnce),
        totalLines = totalLines + game.linesCleared,
    )
}

/** A JSON file written atomically, so a crash mid-write keeps the previous version. */
private class JsonFile<T>(dir: File, name: String, private val read: (String) -> T, private val write: (T) -> String) {
    private val file = AtomicFile(File(dir, name))

    fun load(): T? = try {
        read(file.readFully().decodeToString())
    } catch (_: Exception) {
        null
    }

    @Synchronized
    fun save(value: T) {
        val out = file.startWrite()
        try {
            out.write(write(value).toByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    fun delete() = file.delete()
}

/** The game in progress (with its undo history) and lifetime stats. */
class GameStore private constructor(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val sessionFile = JsonFile(context.filesDir, "game.json", { json.decodeFromString<Session>(it) }, { json.encodeToString(it) })
    private val statsFile = JsonFile(context.filesDir, "stats.json", { json.decodeFromString<Stats>(it) }, { json.encodeToString(it) })
    private val statsState = MutableStateFlow(statsFile.load() ?: Stats())

    val stats: StateFlow<Stats> = statsState

    fun loadSession(): Session? = sessionFile.load()

    fun saveSession(session: Session) = sessionFile.save(session)

    @Synchronized
    fun recordGame(game: GameState) {
        val next = statsState.value.record(game)
        statsFile.save(next)
        statsState.value = next
    }

    companion object {
        @Volatile private var instance: GameStore? = null

        fun get(context: Context): GameStore = instance ?: synchronized(this) {
            instance ?: GameStore(context.applicationContext).also { instance = it }
        }
    }
}

class Settings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val soundState = MutableStateFlow(prefs.getBoolean(KEY_SOUND, true))
    private val hapticsState = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS, true))

    val sound: StateFlow<Boolean> = soundState
    val haptics: StateFlow<Boolean> = hapticsState

    fun setSound(on: Boolean) {
        prefs.edit { putBoolean(KEY_SOUND, on) }
        soundState.value = on
    }

    fun setHaptics(on: Boolean) {
        prefs.edit { putBoolean(KEY_HAPTICS, on) }
        hapticsState.value = on
    }

    companion object {
        private const val KEY_SOUND = "sound"
        private const val KEY_HAPTICS = "haptics"

        @Volatile private var instance: Settings? = null

        fun get(context: Context): Settings = instance ?: synchronized(this) {
            instance ?: Settings(context.applicationContext).also { instance = it }
        }
    }
}
