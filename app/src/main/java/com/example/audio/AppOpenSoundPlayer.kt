package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.R
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Plays the water-drop launch sound once per fresh app open for at most 5 seconds.
 * Uses USAGE_MEDIA so playback is audible on the normal media stream even when
 * the device is on Vibrate/Silent or has system touch sounds disabled.
 */
object AppOpenSoundPlayer {
  private const val TAG = "AppOpenSoundPlayer"
  private const val PLAYBACK_VOLUME = 0.95f
  internal const val MAX_PLAYBACK_DURATION_MS = 5_000L

  private val playedThisLaunch = AtomicBoolean(false)
  private val mainHandler = Handler(Looper.getMainLooper())

  @Volatile
  private var activePlayer: MediaPlayer? = null

  @Volatile
  private var stopTimeoutRunnable: Runnable? = null

  @Volatile
  private var activeFocusRequest: AudioFocusRequest? = null

  @Volatile
  private var activeAudioManager: AudioManager? = null

  /**
   * Call from MainActivity.onCreate when savedInstanceState == null.
   * Ensures the sound plays on every fresh launch (even if the user is already signed in
   * and skips SplashScreen, or reopens the app while the process is still cached).
   */
  fun playOnColdLaunch(context: Context) {
    if (activePlayer != null) return
    playedThisLaunch.set(false)
    playOnceOnLaunch(context)
  }

  fun playOnceOnLaunch(context: Context) {
    if (!playedThisLaunch.compareAndSet(false, true)) return
    val appContext = context.applicationContext
    runCatching {
      val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
      val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

      if (audioManager != null) {
        activeAudioManager = audioManager
        requestTransientFocus(audioManager, audioAttributes)
      }

      val sessionId = audioManager?.generateAudioSessionId() ?: AudioManager.ERROR
      val player = try {
        if (sessionId != AudioManager.ERROR) {
          MediaPlayer.create(appContext, R.raw.app_open_water_sound, audioAttributes, sessionId)
        } else {
          null
        }
      } catch (e: Exception) {
        Log.w(TAG, "MediaPlayer.create with attributes failed, falling back: ${e.message}")
        null
      } ?: MediaPlayer.create(appContext, R.raw.app_open_water_sound)?.apply {
        runCatching { setAudioAttributes(audioAttributes) }
      }

      if (player == null) {
        Log.w(TAG, "Unable to create MediaPlayer for app_open_water_sound")
        playedThisLaunch.set(false)
        abandonFocus()
        return@runCatching
      }

      activePlayer = player
      player.apply {
        setVolume(PLAYBACK_VOLUME, PLAYBACK_VOLUME)
        isLooping = false
        setOnCompletionListener { mp ->
          releasePlayer(mp)
        }
        setOnErrorListener { mp, what, extra ->
          Log.w(TAG, "Audio playback error what=$what extra=$extra")
          releasePlayer(mp)
          true
        }
        start()
      }
      scheduleStopTimeout(player)
    }.onFailure { err ->
      Log.w(TAG, "Skipping app open sound: ${err.message}")
      cancelStopTimeout()
      playedThisLaunch.set(false)
      abandonFocus()
    }
  }

  private fun scheduleStopTimeout(mp: MediaPlayer) {
    cancelStopTimeout()
    val runnable = Runnable {
      if (activePlayer === mp) {
        runCatching {
          if (mp.isPlaying) {
            mp.stop()
          }
        }
        releasePlayer(mp)
      }
    }
    stopTimeoutRunnable = runnable
    mainHandler.postDelayed(runnable, MAX_PLAYBACK_DURATION_MS)
  }

  private fun cancelStopTimeout() {
    stopTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
    stopTimeoutRunnable = null
  }

  private fun requestTransientFocus(audioManager: AudioManager, audioAttributes: AudioAttributes) {
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(audioAttributes)
          .setWillPauseWhenDucked(false)
          .setOnAudioFocusChangeListener { /* short launch chime */ }
          .build()
        activeFocusRequest = request
        audioManager.requestAudioFocus(request)
      } else {
        @Suppress("DEPRECATION")
        audioManager.requestAudioFocus(
          null,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        )
      }
    }
  }

  private fun abandonFocus() {
    val audioManager = activeAudioManager ?: return
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        activeFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        activeFocusRequest = null
      } else {
        @Suppress("DEPRECATION")
        audioManager.abandonAudioFocus(null)
      }
    }
    activeAudioManager = null
  }

  private fun releasePlayer(mp: MediaPlayer) {
    if (activePlayer === mp) {
      cancelStopTimeout()
      activePlayer = null
      abandonFocus()
    }
    runCatching { mp.release() }
  }

  internal fun resetForTesting() {
    cancelStopTimeout()
    playedThisLaunch.set(false)
    activePlayer?.let { runCatching { it.release() } }
    activePlayer = null
    abandonFocus()
  }
}
