package com.grabbly.downloader.ui.quick

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.grabbly.downloader.R
import com.grabbly.downloader.util.SystemActions

/**
 * The "Grably" tile in Quick Settings (the panel you swipe down from the top of the screen). After
 * copying a link in TikTok, Instagram or another app, one tap opens the download popup for it, over
 * the app. Android doesn't let apps see what's copied while they are in the background, so this tap is
 * what lets Grably read the link.
 */
class QuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            subtitle = "Download copied link"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { open() } else open()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun open() {
        val intent = QuickDownloadActivity.forCopiedLink(this)
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        private const val HOW_TO_ADD =
            "Swipe down twice from the top of the screen, tap the pencil (Edit) and drag the Grably tile up."

        /** Asks Android to add the tile (Android 13 and newer), or says how to add it by hand. */
        fun requestAdd(context: Context) {
            if (Build.VERSION.SDK_INT < 33) {
                SystemActions.toast(context, HOW_TO_ADD)
                return
            }
            val statusBar = context.getSystemService(StatusBarManager::class.java) ?: return SystemActions.toast(context, HOW_TO_ADD)
            statusBar.requestAddTileService(
                ComponentName(context, QuickTileService::class.java),
                context.getString(R.string.tile_label),
                Icon.createWithResource(context, R.drawable.ic_stat_download),
                context.mainExecutor,
            ) { result ->
                when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> SystemActions.toast(context, "Grably tile added to Quick Settings")
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> SystemActions.toast(context, "The Grably tile is already in Quick Settings")
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                    else -> SystemActions.toast(context, HOW_TO_ADD)
                }
            }
        }
    }
}
