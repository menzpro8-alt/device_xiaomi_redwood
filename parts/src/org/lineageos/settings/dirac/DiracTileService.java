package org.lineageos.settings.dirac;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

import org.lineageos.settings.R;

public class DiracTileService extends TileService {

    private static final String TAG = "DiracTileService";
    private DiracUtils mDiracUtils;

    @Override
    public void onStartListening() {
        try {
            mDiracUtils = DiracUtils.getInstance(getApplicationContext());
        } catch (Exception e) {
            Log.d(TAG, "Dirac is not present in system");
            mDiracUtils = null;
        }

        Tile tile = getQsTile();
        if (tile != null) {
            tile.setIcon(Icon.createWithResource(this, R.drawable.ic_qs_dirac));
            tile.setLabel(getString(R.string.dirac_title));
            if (mDiracUtils == null) {
                tile.setState(Tile.STATE_UNAVAILABLE);
            } else if (mDiracUtils.isDiracEnabled()) {
                tile.setState(Tile.STATE_ACTIVE);
            } else {
                tile.setState(Tile.STATE_INACTIVE);
            }
            tile.updateTile();
        }
        super.onStartListening();
    }

    @Override
    public void onClick() {
        if (mDiracUtils == null) return;
        Tile tile = getQsTile();
        if (tile != null) {
            boolean enabled = mDiracUtils.isDiracEnabled();
            mDiracUtils.setEnabled(!enabled);
            tile.setState(!enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.updateTile();
        }
    }
}