/*
 * Copyright (C) 2026 The LineageOS Project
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

package org.lineageos.settings.refreshrate;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import org.lineageos.settings.R;

public class RefreshTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile(RefreshUtils.getGlobalRefreshRate(this));
    }

    @Override
    public void onClick() {
        super.onClick();
        float currentRate = RefreshUtils.getGlobalRefreshRate(this);
        float newRate = (currentRate > RefreshUtils.REFRESH_STATE_STANDARD)
                ? RefreshUtils.REFRESH_STATE_STANDARD
                : RefreshUtils.REFRESH_STATE_EXTREME;
        RefreshUtils.setGlobalRefreshRate(this, newRate);
        updateTile(newRate);
    }

    private void updateTile(float rate) {
        final Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        boolean isHigh = rate > RefreshUtils.REFRESH_STATE_STANDARD;
        tile.setIcon(Icon.createWithResource(this,
                isHigh ? R.drawable.ic_qs_refresh_120 : R.drawable.ic_qs_refresh_60));
        tile.setLabel(getString(R.string.refresh_tile_title));
        tile.setSubtitle(isHigh ? "120 Hz" : "60 Hz");
        tile.setState(isHigh ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
