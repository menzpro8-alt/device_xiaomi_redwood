/*
 * Copyright (C) 2025 KamiKaonashi
 *               2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 */

package org.lineageos.settings.useless

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.preference.PreferenceManager
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperAlertDialog
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference
import java.util.Random

class UselessActivity : BaseHyperActivity() {

    private val random = Random()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null
    private var mediaPlayer: MediaPlayer? = null
    private var originalVolume = -1
    private var originalBrightness: Float? = null

    private val vibrationPatterns = arrayOf(
        longArrayOf(0, 100, 100, 100),
        longArrayOf(0, 200, 50, 200, 50, 200),
        longArrayOf(0, 500),
        longArrayOf(0, 50, 50, 50, 50, 50),
        longArrayOf(0, 100, 200, 300, 100, 100),
        longArrayOf(0, 800),
        longArrayOf(0, 25, 25, 25, 25, 25, 25, 25),
    )

    private val randomSentences = arrayOf(
        "Congratulations! You've successfully accomplished absolutely nothing!",
        "This toggle is as useful as a chocolate teapot.",
        "You just wasted 0.003 seconds of your life. Was it worth it?",
        "Fun fact: This button has been pressed 42 times by confused users.",
        "Warning: Excessive use of this toggle may cause mild confusion.",
        "This setting is brought to you by the Department of Redundancy Department.",
        "You've unlocked the achievement: 'Master of Pointless Actions'",
        "Error 404: Functionality not found.",
        "This toggle is working exactly as intended... which is not at all.",
        "Beep boop! Robot sounds make everything seem more important.",
        "Achievement unlocked: Professional Time Waster!",
        "This feature has the same effect as shouting at clouds.",
        "Congratulations! Your uselessness level has increased by 0%!",
        "*BZZZZT* Your phone is now vibrating for no reason!",
        "Screen flicker activated! Because why not?",
        "Your device is now experiencing a mild existential crisis.",
    )

    private val warningMessages = arrayOf(
        "Are you sure you want to enable this completely useless feature?",
        "Warning: This action will have absolutely no effect on your device!",
        "Caution: Proceeding will result in nothing happening whatsoever.",
        "Alert: This toggle exists purely for entertainment purposes.",
        "Notice: No electrons were harmed in the making of this toggle.",
        "Disclaimer: This setting is certified 100% useless by experts.",
        "Warning: May cause sudden urges to toggle more useless settings.",
        "Alert: May cause random vibrations and screen flickering!",
        "Caution: Side effects include pointless buzzing and blinking.",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)

        setContent {
            HyperMiuixTheme {
                var uselessEnabled by remember {
                    mutableStateOf(prefs.getBoolean("useless_mode", false))
                }
                var warningDialogMsg by remember { mutableStateOf<String?>(null) }
                var statusDialogMsg by remember { mutableStateOf<String?>(null) }

                HyperScaffold(
                    title = stringResource(R.string.useless_mode_title),
                    subtitle = stringResource(R.string.useless_mode_summary),
                    onBack = { finish() },
                ) {
                    item(key = "useless_toggle") {
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.useless_mode_title),
                                summary = if (uselessEnabled) {
                                    stringResource(R.string.useless_mode_enabled_summary)
                                } else {
                                    stringResource(R.string.useless_mode_disabled_summary)
                                },
                                checked = uselessEnabled,
                                onCheckedChange = { newVal ->
                                    performRandomEffects()
                                    if (newVal) {
                                        vibrateOneShot(200)
                                        warningDialogMsg = warningMessages[random.nextInt(warningMessages.size)]
                                    } else {
                                        uselessEnabled = false
                                        prefs.edit().putBoolean("useless_mode", false).apply()
                                        vibrateOneShot(300)
                                        performRandomEffects()
                                        statusDialogMsg = randomSentences[random.nextInt(randomSentences.size)]
                                    }
                                },
                            )
                        }
                    }

                    item(key = "useless_info") {
                        HyperSmallTitle(stringResource(R.string.useless_info_category))
                        HyperInfoCard(
                            title = stringResource(R.string.useless_info_title),
                            summary = stringResource(R.string.useless_info_summary),
                        )
                    }
                }

                warningDialogMsg?.let { msg ->
                    HyperAlertDialog(
                        title = stringResource(R.string.useless_mode_warning_title),
                        message = msg,
                        confirmText = stringResource(R.string.useless_mode_accept),
                        dismissText = stringResource(R.string.useless_mode_cancel),
                        onConfirm = {
                            warningDialogMsg = null
                            vibrateWaveform(longArrayOf(0, 100, 50, 100, 50, 300))
                            uselessEnabled = true
                            prefs.edit().putBoolean("useless_mode", true).apply()
                            performScreenFlicker()
                            performRandomEffects()
                            statusDialogMsg = randomSentences[random.nextInt(randomSentences.size)]
                        },
                        onDismiss = {
                            warningDialogMsg = null
                            vibrateOneShot(500)
                        },
                    )
                }

                statusDialogMsg?.let { msg ->
                    HyperAlertDialog(
                        title = stringResource(R.string.useless_mode_status_title),
                        message = msg,
                        confirmText = stringResource(R.string.useless_mode_amazing),
                        onConfirm = {
                            statusDialogMsg = null
                            if (random.nextBoolean()) vibrateOneShot(100)
                        },
                        onDismiss = { statusDialogMsg = null },
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        mainHandler.removeCallbacksAndMessages(null)
        restoreOriginalBrightness()
        cleanupMediaPlayer()
        restoreOriginalVolume()
    }

    private fun vibrateOneShot(ms: Long) {
        val v = vibrator ?: return
        if (v.hasVibrator()) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun vibrateWaveform(pattern: LongArray) {
        val v = vibrator ?: return
        if (v.hasVibrator()) {
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }

    private fun performRandomEffects() {
        if (random.nextFloat() < 0.7f) {
            vibrateWaveform(vibrationPatterns[random.nextInt(vibrationPatterns.size)])
        }
        if (random.nextFloat() < 0.5f) {
            performScreenFlicker()
        }
        playRandomSound()
    }

    private fun playRandomSound() {
        if (random.nextFloat() >= 0.15f) return
        val am = audioManager ?: return
        try {
            cleanupMediaPlayer()
            if (originalVolume < 0) {
                originalVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0)

            val afd = resources.openRawResourceFd(R.raw.useless_sound)
            if (afd == null) {
                restoreOriginalVolume()
                return
            }
            val player = MediaPlayer()
            mediaPlayer = player
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                player.prepare()
            } finally {
                afd.close()
            }
            player.setOnCompletionListener {
                cleanupMediaPlayer()
                restoreOriginalVolume()
            }
            player.setOnErrorListener { _, _, _ ->
                cleanupMediaPlayer()
                restoreOriginalVolume()
                true
            }
            player.start()
        } catch (e: Exception) {
            Log.e("UselessActivity", "Error playing sound", e)
            cleanupMediaPlayer()
            restoreOriginalVolume()
        }
    }

    private fun cleanupMediaPlayer() {
        mediaPlayer?.let {
            try {
                it.stop()
            } catch (_: Exception) {
            }
            it.release()
            mediaPlayer = null
        }
    }

    private fun restoreOriginalVolume() {
        if (originalVolume >= 0) {
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0)
            originalVolume = -1
        }
    }

    private fun restoreOriginalBrightness() {
        val orig = originalBrightness ?: return
        val w = window ?: return
        val params = w.attributes
        params.screenBrightness = orig
        w.attributes = params
        originalBrightness = null
    }

    private fun performScreenFlicker() {
        val w = window ?: return
        mainHandler.removeCallbacksAndMessages(null)
        val params = w.attributes
        if (originalBrightness == null) {
            originalBrightness = params.screenBrightness
        }
        val dim = Runnable {
            val p = w.attributes
            p.screenBrightness = 0.1f
            w.attributes = p
        }
        val bright = Runnable {
            val p = w.attributes
            p.screenBrightness = 1.0f
            w.attributes = p
        }
        val restore = Runnable {
            restoreOriginalBrightness()
        }
        mainHandler.post(dim)
        mainHandler.postDelayed(bright, 100)
        mainHandler.postDelayed(dim, 200)
        mainHandler.postDelayed(bright, 300)
        mainHandler.postDelayed(dim, 400)
        mainHandler.postDelayed(bright, 500)
        mainHandler.postDelayed(restore, 600)
    }
}
