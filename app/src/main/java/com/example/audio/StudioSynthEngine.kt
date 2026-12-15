package com.example.audio

import android.content.Context
import com.example.ai.SongComposition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

data class SynthesizedAudioTrack(
    val wavFile: File,
    val waveform: List<Float>,
    val durationMs: Long
)

/**
 * Real multi-track PCM WAV synthesizer driven by Gemini's BPM, musical key,
 * chord progression, genre drum pattern, and melody variation seed.
 */
object StudioSynthEngine {

    private const val SAMPLE_RATE = 22050

    suspend fun synthesizeTrack(
        context: Context,
        song: SongComposition,
        variationSeed: Int = 1
    ): SynthesizedAudioTrack = withContext(Dispatchers.Default) {
        val bpm = (song.bpm + if (variationSeed == 2) 3 else 0).coerceIn(72, 150)
        val stepDurationSec = 60.0 / bpm / 4.0 // 16th-note step
        val totalBars = 16 // 16 bars = ~32-44 seconds depending on BPM
        val totalSteps = totalBars * 16
        val totalDurationSec = totalSteps * stepDurationSec
        val totalSamples = (totalDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(SAMPLE_RATE * 10)
        val mix = FloatArray(totalSamples)

        val chords = parseChords(song.chordProgression, song.musicalKey)
        val genreLower = "${song.genre} ${song.styleTags}".lowercase()
        val isHausaTrad = "hausa" in genreLower || "kalangu" in genreLower || "traditional" in genreLower
        val isHipHop = "hip-hop" in genreLower || "trap" in genreLower || "drill" in genreLower || "rap" in genreLower
        val isAmapiano = "amapiano" in genreLower
        val isGospelOrRnB = "gospel" in genreLower || "r&b" in genreLower || "soul" in genreLower

        val melodyScale = if (song.musicalKey.contains("minor", ignoreCase = true) ||
            chords.firstOrNull()?.isMinor == true
        ) {
            intArrayOf(0, 3, 5, 7, 10, 12, 15) // Minor pentatonic + octave
        } else {
            intArrayOf(0, 2, 4, 7, 9, 12, 14) // Major pentatonic + octave
        }
        val melodyPattern = if (variationSeed == 1) {
            intArrayOf(0, -1, 2, 3, 4, -1, 3, 2, 0, -1, 4, 5, 4, 3, 2, -1)
        } else {
            intArrayOf(4, -1, 5, 4, 2, 3, -1, 0, 2, 4, -1, 6, 5, 4, 2, -1)
        }

        // Render bar by bar (each bar = 16 steps)
        for (bar in 0 until totalBars) {
            val chord = chords[bar % chords.size]
            val barStartSample = (bar * 16 * stepDurationSec * SAMPLE_RATE).toInt()
            val barLengthSamples = (16 * stepDurationSec * SAMPLE_RATE).toInt()
            val energy = when {
                bar < 2 -> 0.55f // Intro
                bar in 6..11 -> 1.0f // Chorus peak
                bar >= 14 -> 0.72f // Outro
                else -> 0.85f // Verse
            }

            // 1. Warm Chord Pad / Electric Keys Layer
            addChordPad(
                mix = mix,
                startSample = barStartSample,
                lengthSamples = barLengthSamples,
                rootMidi = chord.rootMidi + 12,
                isMinor = chord.isMinor,
                gain = 0.16f * energy,
                warm = !isHipHop
            )

            for (step in 0 until 16) {
                val stepStart = ((bar * 16 + step) * stepDurationSec * SAMPLE_RATE).toInt()
                if (stepStart >= totalSamples) break

                // 2. Kick Drum / 808 / Amapiano Log Drum
                val hitKick = when {
                    isHipHop -> step == 0 || step == 6 || step == 10 || (variationSeed == 2 && step == 13)
                    isAmapiano -> step == 0 || step == 4 || step == 8 || step == 12
                    else -> step == 0 || step == 3 || step == 6 || step == 8 || step == 14 // Afrobeats / Hausa syncopation
                }
                if (hitKick) {
                    val kickLen = if (isHipHop) 0.34 else 0.20
                    addKick(mix, stepStart, kickLen, startHz = if (isHipHop) 128.0 else 118.0, endHz = 44.0, gain = 0.42f * energy)
                }

                // 3. Snare / Clap / Rimshot
                val hitSnare = when {
                    isHipHop || isGospelOrRnB -> step == 4 || step == 12
                    else -> step == 4 || step == 10 || step == 12 // Afrobeats clave rim
                }
                if (hitSnare && bar >= 1) {
                    addSnareOrRim(mix, stepStart, isRim = !isHipHop && step == 10, gain = 0.24f * energy)
                }

                // 4. Kalangu Talking Drum OR Shaker / Hi-hat groove
                if (isHausaTrad && (step == 2 || step == 5 || step == 9 || step == 14)) {
                    addKalanguDrum(
                        mix = mix,
                        startSample = stepStart,
                        baseFreq = midiToFreq(chord.rootMidi + 7),
                        glideUp = (step == 2 || step == 9),
                        gain = 0.25f * energy
                    )
                }
                if (step % 2 == 0 || (isHipHop && (step == 7 || step == 11 || step == 15))) {
                    addHiHat(mix, stepStart, open = (step == 14), gain = if (step % 4 == 2) 0.11f else 0.06f)
                }

                // 5. Bassline / Log-Drum note
                val hitBass = when {
                    isAmapiano -> step == 0 || step == 3 || step == 7 || step == 10 || step == 14
                    else -> step == 0 || step == 6 || step == 8 || step == 12
                }
                if (hitBass) {
                    val bassMidi = chord.rootMidi - 12 + if (step == 12) 7 else 0
                    addBassNote(
                        mix = mix,
                        startSample = stepStart,
                        durationSec = stepDurationSec * 2.2,
                        freq = midiToFreq(bassMidi),
                        gain = (if (isAmapiano) 0.34f else 0.26f) * energy
                    )
                }

                // 6. Melodic Synth / Plucked Lead (Chorus & Verse)
                if (bar >= 2) {
                    val degreeIdx = melodyPattern[step]
                    if (degreeIdx >= 0) {
                        val semitoneOffset = melodyScale[degreeIdx % melodyScale.size]
                        val leadMidi = chord.rootMidi + 24 + semitoneOffset
                        addLeadPluck(
                            mix = mix,
                            startSample = stepStart,
                            durationSec = stepDurationSec * 1.9,
                            freq = midiToFreq(leadMidi),
                            gain = (if (bar in 6..11) 0.21f else 0.14f),
                            brassLike = isHausaTrad
                        )
                    }
                }
            }
        }

        // Soft limiter + Fade in/out + 16-bit PCM WAV output
        val outDir = File(context.cacheDir, "suno_tracks").apply { if (!exists()) mkdirs() }
        val outFile = File(outDir, "suno_v${variationSeed}_${System.currentTimeMillis()}.wav")
        val pcmBytes = ByteArray(totalSamples * 2)
        val fadeSamples = (SAMPLE_RATE * 0.4).toInt()

        for (i in 0 until totalSamples) {
            var env = 1.0f
            if (i < 440) env = i / 440f
            if (i > totalSamples - fadeSamples) {
                env = ((totalSamples - i).coerceAtLeast(0)) / fadeSamples.toFloat()
            }
            val limited = tanh((mix[i] * env * 1.15f).toDouble()).toFloat()
            val sample16 = (limited.coerceIn(-1f, 1f) * 32767f).toInt()
            pcmBytes[i * 2] = (sample16 and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((sample16 ushr 8) and 0xFF).toByte()
        }

        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
            bos.write(buildWavHeader(pcmBytes.size, SAMPLE_RATE, channels = 1, bitsPerSample = 16))
            bos.write(pcmBytes)
            bos.flush()
        }

        // Extract 48 normalized waveform bars for UI visualizer
        val barsCount = 48
        val chunk = (totalSamples / barsCount).coerceAtLeast(1)
        val waveform = List(barsCount) { b ->
            val start = b * chunk
            val end = ((b + 1) * chunk).coerceAtMost(totalSamples)
            var peak = 0f
            var idx = start
            while (idx < end) {
                val a = abs(mix[idx])
                if (a > peak) peak = a
                idx += 8
            }
            peak.coerceIn(0.15f, 1.0f)
        }

        SynthesizedAudioTrack(
            wavFile = outFile,
            waveform = waveform,
            durationMs = (totalDurationSec * 1000.0).toLong()
        )
    }

    private data class ParsedChord(val rootMidi: Int, val isMinor: Boolean)

    private fun parseChords(progression: List<String>, fallbackKey: String): List<ParsedChord> {
        val parsed = progression.mapNotNull { parseSingleChord(it) }
        if (parsed.isNotEmpty()) return parsed
        val root = parseSingleChord(fallbackKey) ?: ParsedChord(45, true) // A2 minor
        return if (root.isMinor) {
            listOf(
                root,
                ParsedChord(root.rootMidi - 4, false), // VI
                ParsedChord(root.rootMidi + 3, false), // III
                ParsedChord(root.rootMidi - 2, false)  // VII
            )
        } else {
            listOf(
                root,
                ParsedChord(root.rootMidi + 7, false), // V
                ParsedChord(root.rootMidi + 9, true),  // vi
                ParsedChord(root.rootMidi + 5, false)  // IV
            )
        }
    }

    private fun parseSingleChord(symbol: String): ParsedChord? {
        val clean = symbol.trim()
        if (clean.isEmpty()) return null
        val letter = clean[0].uppercaseChar()
        val baseOffset = when (letter) {
            'C' -> 0
            'D' -> 2
            'E' -> 4
            'F' -> 5
            'G' -> 7
            'A' -> 9
            'B' -> 11
            else -> return null
        }
        val accidental = when {
            clean.length > 1 && clean[1] == '#' -> 1
            clean.length > 1 && clean[1] == 'b' -> -1
            else -> 0
        }
        val isMinor = clean.contains("m", ignoreCase = true) && !clean.contains("maj", ignoreCase = true)
        return ParsedChord(rootMidi = 48 + baseOffset + accidental, isMinor = isMinor)
    }

    private fun midiToFreq(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    private fun addChordPad(
        mix: FloatArray,
        startSample: Int,
        lengthSamples: Int,
        rootMidi: Int,
        isMinor: Boolean,
        gain: Float,
        warm: Boolean
    ) {
        val f1 = midiToFreq(rootMidi)
        val f2 = midiToFreq(rootMidi + if (isMinor) 3 else 4)
        val f3 = midiToFreq(rootMidi + 7)
        val end = (startSample + lengthSamples).coerceAtMost(mix.size)
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val prog = (i - startSample).toDouble() / lengthSamples
            val env = (sin(PI * prog).coerceAtLeast(0.0)).toFloat()
            val v = sin(2.0 * PI * f1 * t) +
                0.75 * sin(2.0 * PI * f2 * t) +
                0.75 * sin(2.0 * PI * f3 * t) +
                if (warm) 0.2 * sin(4.0 * PI * f1 * t) else 0.0
            mix[i] += (v / 2.7 * env * gain).toFloat()
        }
    }

    private fun addKick(
        mix: FloatArray,
        startSample: Int,
        durationSec: Double,
        startHz: Double,
        endHz: Double,
        gain: Float
    ) {
        val len = (durationSec * SAMPLE_RATE).toInt()
        val end = (startSample + len).coerceAtMost(mix.size)
        var phase = 0.0
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val freq = endHz + (startHz - endHz) * exp(-t * 28.0)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * (1.0 / (durationSec * 0.4))).toFloat()
            mix[i] += (sin(phase) * env * gain).toFloat()
        }
    }

    private fun addSnareOrRim(mix: FloatArray, startSample: Int, isRim: Boolean, gain: Float) {
        val len = ((if (isRim) 0.08 else 0.16) * SAMPLE_RATE).toInt()
        val end = (startSample + len).coerceAtMost(mix.size)
        var seed = startSample * 1664525 + 1013904223
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            seed = seed * 1664525 + 1013904223
            val noise = ((seed shr 16) and 0xFFFF) / 32768.0 - 1.0
            val tone = sin(2.0 * PI * (if (isRim) 760.0 else 195.0) * t)
            val env = exp(-t * (if (isRim) 45.0 else 22.0)).toFloat()
            mix[i] += ((if (isRim) 0.65 * tone + 0.35 * noise else 0.7 * noise + 0.3 * tone) * env * gain).toFloat()
        }
    }

    private fun addKalanguDrum(
        mix: FloatArray,
        startSample: Int,
        baseFreq: Double,
        glideUp: Boolean,
        gain: Float
    ) {
        val len = (0.22 * SAMPLE_RATE).toInt()
        val end = (startSample + len).coerceAtMost(mix.size)
        var phase = 0.0
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val freq = if (glideUp) baseFreq * (0.9 + 0.45 * (1.0 - exp(-t * 14.0)))
            else baseFreq * (1.3 - 0.35 * (1.0 - exp(-t * 12.0)))
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * 11.0).toFloat()
            mix[i] += ((sin(phase) + 0.3 * sin(2.0 * phase)) * env * gain).toFloat()
        }
    }

    private fun addHiHat(mix: FloatArray, startSample: Int, open: Boolean, gain: Float) {
        val len = ((if (open) 0.14 else 0.045) * SAMPLE_RATE).toInt()
        val end = (startSample + len).coerceAtMost(mix.size)
        var seed = startSample * 1103515245 + 12345
        var prev = 0.0
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            seed = seed * 1103515245 + 12345
            val raw = ((seed shr 16) and 0xFFFF) / 32768.0 - 1.0
            val hp = raw - prev
            prev = raw
            val env = exp(-t * (if (open) 18.0 else 65.0)).toFloat()
            mix[i] += (hp * 0.5 * env * gain).toFloat()
        }
    }

    private fun addBassNote(
        mix: FloatArray,
        startSample: Int,
        durationSec: Double,
        freq: Double,
        gain: Float
    ) {
        val len = (durationSec * SAMPLE_RATE).toInt()
        val end = (startSample + len).coerceAtMost(mix.size)
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val env = exp(-t * 5.2).toFloat()
            val v = 0.78 * sin(2.0 * PI * freq * t) + 0.22 * sin(4.0 * PI * freq * t)
            mix[i] += (v * env * gain).toFloat()
        }
    }

    private fun addLeadPluck(
        mix: FloatArray,
        startSample: Int,
        durationSec: Double,
        freq: Double,
        gain: Float,
        brassLike: Boolean
    ) {
        val len = (durationSec * SAMPLE_RATE).toInt()
        val end = (startSample + len).coerceAtMost(mix.size)
        for (i in startSample until end) {
            val t = (i - startSample).toDouble() / SAMPLE_RATE
            val attack = (t / 0.015).coerceAtMost(1.0)
            val env = (attack * exp(-t * (if (brassLike) 4.0 else 6.5))).toFloat()
            val v = if (brassLike) {
                0.65 * sin(2.0 * PI * freq * t) + 0.30 * sin(4.0 * PI * freq * t) + 0.15 * sin(6.0 * PI * freq * t)
            } else {
                0.75 * sin(2.0 * PI * freq * t) + 0.25 * sin(4.0 * PI * freq * t)
            }
            mix[i] += (v * env * gain).toFloat()
        }
    }

    private fun buildWavHeader(
        pcmDataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val totalDataLen = pcmDataSize + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        return byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            (totalDataLen and 0xff).toByte(),
            ((totalDataLen shr 8) and 0xff).toByte(),
            ((totalDataLen shr 16) and 0xff).toByte(),
            ((totalDataLen shr 24) and 0xff).toByte(),
            'W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(),
            'f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(),
            16, 0, 0, 0, // Subchunk1Size = 16
            1, 0,       // AudioFormat = 1 (PCM)
            channels.toByte(), 0,
            (sampleRate and 0xff).toByte(),
            ((sampleRate shr 8) and 0xff).toByte(),
            ((sampleRate shr 16) and 0xff).toByte(),
            ((sampleRate shr 24) and 0xff).toByte(),
            (byteRate and 0xff).toByte(),
            ((byteRate shr 8) and 0xff).toByte(),
            ((byteRate shr 16) and 0xff).toByte(),
            ((byteRate shr 24) and 0xff).toByte(),
            blockAlign.toByte(), 0,
            bitsPerSample.toByte(), 0,
            'd'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte(),
            (pcmDataSize and 0xff).toByte(),
            ((pcmDataSize shr 8) and 0xff).toByte(),
            ((pcmDataSize shr 16) and 0xff).toByte(),
            ((pcmDataSize shr 24) and 0xff).toByte()
        )
    }
}
