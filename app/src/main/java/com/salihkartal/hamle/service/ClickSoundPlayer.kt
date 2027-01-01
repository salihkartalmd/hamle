package com.salihkartal.hamle.service

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.salihkartal.hamle.data.ClockSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates a short, warm mechanical chess-clock click in memory (no bundled audio assets).
 * Focus has a slightly deeper wooden thock; Break has a slightly crisper lighter click.
 */
object ClickSoundPlayer {

  private const val SAMPLE_RATE = 24_000
  private const val DURATION_MS = 32
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val focusPcm: ShortArray by lazy { synthesizeClick(baseFreqHz = 540.0, overtoneHz = 1280.0, decay = 95.0) }
  private val breakPcm: ShortArray by lazy { synthesizeClick(baseFreqHz = 760.0, overtoneHz = 1720.0, decay = 115.0) }

  fun playSwitch(toSide: ClockSide) {
    val pcm = if (toSide == ClockSide.FOCUS) focusPcm else breakPcm
    scope.launch {
      runCatching {
        val track = AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build(),
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build(),
          )
          .setTransferMode(AudioTrack.MODE_STATIC)
          .setBufferSizeInBytes(pcm.size * 2)
          .build()
        try {
          track.write(pcm, 0, pcm.size)
          track.play()
          kotlinx.coroutines.delay(DURATION_MS.toLong() + 40L)
        } finally {
          runCatching { track.stop() }
          runCatching { track.release() }
        }
      }
    }
  }

  private fun synthesizeClick(baseFreqHz: Double, overtoneHz: Double, decay: Double): ShortArray {
    val count = (SAMPLE_RATE * DURATION_MS) / 1000
    val data = ShortArray(count)
    for (i in 0 until count) {
      val t = i.toDouble() / SAMPLE_RATE.toDouble()
      val env = exp(-t * decay)
      val attack = if (i < 16) i / 16.0 else 1.0
      val body = sin(2.0 * PI * baseFreqHz * t) * 0.65 +
        sin(2.0 * PI * overtoneHz * t) * 0.25 +
        sin(2.0 * PI * (baseFreqHz * 0.5) * t) * 0.10
      val sample = (body * env * attack * 0.42 * Short.MAX_VALUE).toInt()
        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
      data[i] = sample.toShort()
    }
    return data
  }
}
