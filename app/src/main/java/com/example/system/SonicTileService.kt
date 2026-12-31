package com.example.system

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.SonicApplication
import com.example.audio.SonicForegroundService

/**
 * Quick Settings Tile to toggle Sonic 31 Pro Master Power directly from the Android status shade.
 */
class SonicTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = applicationContext as? SonicApplication ?: return
        SonicForegroundService.start(this)
        app.container.toggleMasterPower()
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = applicationContext as? SonicApplication ?: return
        val state = app.container.effectState.value
        tile.state = if (state.masterEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Sonic 31"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            tile.subtitle = if (state.masterEnabled) {
                if (state.eightDEnabled) "8D • ${state.activePresetName}" else state.activePresetName
            } else {
                "Off"
            }
        }
        tile.updateTile()
    }
}
