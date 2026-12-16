/*
 * Copyright (C) 2020-2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.speaker

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSwitchPreference
import java.io.IOException

class ClearSpeakerActivity : BaseHyperActivity() {

    private var audioManager: AudioManager? = null
    private var mediaPlayer: MediaPlayer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isPlaying by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        setContent {
            HyperMiuixTheme {
                HyperScaffold(
                    title = stringResource(R.string.clear_speaker_title),
                    subtitle = stringResource(R.string.clear_speaker_summary),
                    onBack = { finish() },
                ) {
                    item(key = "clear_speaker_switch") {
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.clear_speaker_title),
                                summary = stringResource(R.string.clear_speaker_summary),
                                checked = isPlaying,
                                enabled = !isPlaying,
                                onCheckedChange = { enabled ->
                                    if (enabled && startPlaying()) {
                                        mainHandler.removeCallbacksAndMessages(null)
                                        mainHandler.postDelayed({ stopPlaying() }, 30_000L)
                                    }
                                },
                            )
                        }
                    }
                    item(key = "clear_speaker_desc") {
                        Spacer(modifier = Modifier.height(12.dp))
                        HyperInfoCard(summary = stringResource(R.string.clear_speaker_description))
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        mainHandler.removeCallbacksAndMessages(null)
        stopPlaying()
    }

    private fun startPlaying(): Boolean {
        audioManager?.setParameters("status_earpiece_clean=on")
        volumeControlStream = AudioManager.STREAM_MUSIC
        val player = MediaPlayer()
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        player.isLooping = true
        return try {
            resources.openRawResourceFd(R.raw.clear_speaker_sound).use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            player.setVolume(1.0f, 1.0f)
            player.prepare()
            player.start()
            mediaPlayer = player
            isPlaying = true
            true
        } catch (e: IOException) {
            Log.e("ClearSpeakerActivity", "Failed to play speaker clean sound!", e)
            player.release()
            audioManager?.setParameters("status_earpiece_clean=off")
            isPlaying = false
            false
        }
    }

    private fun stopPlaying() {
        mediaPlayer?.let { player ->
            try {
                if (player.isPlaying) {
                    player.stop()
                }
            } catch (_: IllegalStateException) {
            }
            player.reset()
            player.release()
            mediaPlayer = null
        }
        audioManager?.setParameters("status_earpiece_clean=off")
        isPlaying = false
    }
}
