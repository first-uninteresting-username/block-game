package io.github.first_uninteresting_username.blockgame

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Sound effects synthesized at runtime: short sine tones with soft envelopes.
 * Nothing is bundled. Each effect renders into a static AudioTrack that is
 * released once it has played.
 */
class Sfx {
    private val worker = Executors.newSingleThreadScheduledExecutor()

    fun place() = play(listOf(Note(semitone = -5, start = 0.0, length = 0.07, volume = 0.35, drop = 0.15)))

    /** Rising notes, one more per line and higher with the streak. */
    fun clear(lines: Int, multiplier: Int) {
        val root = min(multiplier - 1, 7) * 2
        val notes = PENTATONIC.take(min(lines + 1, PENTATONIC.size)).mapIndexed { i, step ->
            Note(semitone = root + step, start = i * 0.055, length = 0.22, volume = 0.3)
        }
        play(notes)
    }

    fun perfect() = play(
        listOf(0, 4, 7, 12, 16).mapIndexed { i, s -> Note(semitone = s + 7, start = i * 0.04, length = 0.6, volume = 0.22) },
    )

    fun reject() = play(listOf(Note(semitone = -17, start = 0.0, length = 0.09, volume = 0.25)))

    fun gameOver() = play(
        listOf(7, 3, 0, -5).mapIndexed { i, s -> Note(semitone = s, start = i * 0.16, length = 0.3, volume = 0.28) },
    )

    fun release() = worker.shutdown()

    private data class Note(
        val semitone: Int,
        val start: Double,
        val length: Double,
        val volume: Double,
        /** Fraction the pitch falls over the note, for percussive sounds. */
        val drop: Double = 0.0,
    )

    private fun play(notes: List<Note>) {
        if (worker.isShutdown) return
        worker.execute {
            val pcm = render(notes)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val millis = pcm.size * 1000L / RATE + 100
            worker.schedule({ track.release() }, millis, TimeUnit.MILLISECONDS)
        }
    }

    private fun render(notes: List<Note>): ShortArray {
        val total = notes.maxOf { it.start + it.length }
        val out = DoubleArray((total * RATE).toInt() + 1)
        for (note in notes) {
            val freq = BASE * 2.0.pow(note.semitone / 12.0)
            val from = (note.start * RATE).toInt()
            val count = (note.length * RATE).toInt()
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val f = freq * (1 - note.drop * t)
                phase += 2 * PI * f / RATE
                val attack = min(1.0, i / (0.004 * RATE))
                val env = attack * exp(-5.0 * t)
                // A little second harmonic makes the tone rounder than a pure sine.
                out[from + i] += note.volume * env * (sin(phase) + 0.25 * sin(2 * phase))
            }
        }
        return ShortArray(out.size) { (out[it].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }
    }

    private companion object {
        const val RATE = 44_100
        const val BASE = 523.25 // C5
        val PENTATONIC = listOf(0, 2, 4, 7, 9, 12)
    }
}
