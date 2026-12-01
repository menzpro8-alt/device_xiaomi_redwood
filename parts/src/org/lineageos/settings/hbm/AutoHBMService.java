/*
 * Copyright (C) 2016 The OmniROM Project
 * Copyright (C) 2022 The Evolution X Project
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

package org.lineageos.settings.hbm;

import android.app.KeyguardManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import androidx.preference.PreferenceManager;

import org.lineageos.settings.display.DcDimmingTileService;
import org.lineageos.settings.utils.FileUtils;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class AutoHBMService extends Service {

    private static boolean mAutoHBMActive = false;
    private volatile float mCurrentLux = 0f;
    private boolean mDisableScheduled = false;
    private ExecutorService mExecutorService;
    private Handler mHandler;

    private SensorManager mSensorManager;
    private Sensor mLightSensor;

    private SharedPreferences mSharedPrefs;

    private final Runnable mDisableHbmRunnable = () -> {
        mDisableScheduled = false;
        float luxThreshold = Float.parseFloat(
                mSharedPrefs.getString(HBMUtils.KEY_AUTO_HBM_THRESHOLD, "20000"));
        if (mAutoHBMActive && mCurrentLux < luxThreshold) {
            mAutoHBMActive = false;
            submit(() -> enableHBM(false));
        }
    };

    public void activateLightSensorRead() {
        submit(() -> {
            mSensorManager = (SensorManager) getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
            if (mSensorManager != null) {
                mLightSensor = mSensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
                if (mLightSensor != null) {
                    mSensorManager.registerListener(mSensorEventListener, mLightSensor, SensorManager.SENSOR_DELAY_NORMAL);
                }
            }
        });
    }

    public void deactivateLightSensorRead() {
        if (mHandler != null) {
            mHandler.removeCallbacks(mDisableHbmRunnable);
        }
        mDisableScheduled = false;
        submit(() -> {
            if (mSensorManager != null) {
                mSensorManager.unregisterListener(mSensorEventListener);
            }
            mAutoHBMActive = false;
            // Do NOT write to HBM sysfs while screen is off/suspending — writing to
            // DRM/DSI panel nodes during suspend can wedge the display until reboot.
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isInteractive() && isCurrentlyEnabled()) {
                enableHBM(false);
            }
        });
    }

    private void enableHBM(boolean enable) {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm == null || !pm.isInteractive()) {
            return;
        }
        String node = HBMUtils.getHbmNode();
        if (!FileUtils.isFileWritable(node)) {
            return;
        }
        if (enable) {
            FileUtils.writeLine(node, "1");
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 255);
        } else {
            FileUtils.writeLine(node, "0");
        }
    }

    private boolean isCurrentlyEnabled() {
        return FileUtils.getFileValueAsBoolean(HBMUtils.getHbmNode(), false);
    }

    private SensorEventListener mSensorEventListener = new SensorEventListener() {

        @Override
        public void onSensorChanged(SensorEvent event) {
            float lux = event.values[0];
            mCurrentLux = lux;
            KeyguardManager km =
                (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            boolean keyguardShowing = km != null && km.isKeyguardLocked();
            float luxThreshold = Float.parseFloat(mSharedPrefs.getString(HBMUtils.KEY_AUTO_HBM_THRESHOLD, "20000"));
            long timeToDisableHBM = Long.parseLong(mSharedPrefs.getString(HBMUtils.KEY_HBM_DISABLE_TIME, "1"));
            boolean dcDimmingEnabled = mSharedPrefs.getBoolean(DcDimmingTileService.DC_DIMMING_ENABLE_KEY, false);

            if (lux > luxThreshold) {
                if (mDisableScheduled) {
                    mHandler.removeCallbacks(mDisableHbmRunnable);
                    mDisableScheduled = false;
                }
                if ((!mAutoHBMActive || !isCurrentlyEnabled()) && !keyguardShowing && !dcDimmingEnabled) {
                    mAutoHBMActive = true;
                    submit(() -> enableHBM(true));
                }
            } else if (lux < luxThreshold) {
                if (mAutoHBMActive && !mDisableScheduled) {
                    mDisableScheduled = true;
                    mHandler.postDelayed(mDisableHbmRunnable, timeToDisableHBM * 1000L);
                }
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
            // do nothing
        }
    };

    private BroadcastReceiver mScreenStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_ON.equals(intent.getAction())) {
                activateLightSensorRead();
            } else if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                deactivateLightSensorRead();
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        mHandler = new Handler(Looper.getMainLooper());
        mExecutorService = Executors.newSingleThreadExecutor();
        IntentFilter screenStateFilter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        screenStateFilter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(mScreenStateReceiver, screenStateFilter, Context.RECEIVER_NOT_EXPORTED);
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isInteractive()) {
            activateLightSensorRead();
        }
    }

    private Future<?> submit(Runnable runnable) {
        if (mExecutorService == null || mExecutorService.isShutdown()) {
            return null;
        }
        return mExecutorService.submit(runnable);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mHandler != null) {
            mHandler.removeCallbacksAndMessages(null);
        }
        mDisableScheduled = false;
        unregisterReceiver(mScreenStateReceiver);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isInteractive()) {
            deactivateLightSensorRead();
        }
        if (mExecutorService != null) {
            mExecutorService.shutdownNow();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
