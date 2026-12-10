package dev.akshay.netmodetoggle

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class NetworkModeTileService : TileService() {

    private val worker = Executors.newSingleThreadExecutor()

    private val binderListener = Shizuku.OnBinderReceivedListener { refresh() }

    override fun onStartListening() {
        super.onStartListening()
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        refresh()
    }

    override fun onStopListening() {
        Shizuku.removeBinderReceivedListener(binderListener)
        super.onStopListening()
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        when (NetworkModeController.shizukuStatus()) {
            Status.ShizukuNotRunning -> {
                // Without Shizuku we can only take the user to the system setting.
                openActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
                return
            }
            Status.ShizukuNoPermission -> {
                openActivity(Intent(this, MainActivity::class.java))
                return
            }
            else -> Unit
        }
        qsTile?.apply { subtitle = "Switching…"; updateTile() }
        worker.execute { render(NetworkModeController.toggle()) }
    }

    private fun refresh() {
        if (!worker.isShutdown) worker.execute { render(NetworkModeController.read()) }
    }

    private fun render(status: Status) {
        val tile = qsTile ?: return
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        when (status) {
            is Status.Ready -> {
                tile.label = status.mode.label
                tile.subtitle = NetworkModeController.simLabel(this, status.subId)
                tile.state = if (status.mode == Mode.NR) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            }
            Status.ShizukuNotRunning -> setup(tile, "Shizuku not running")
            Status.ShizukuNoPermission -> setup(tile, "Tap to grant access")
            Status.NoDataSim -> {
                tile.label = getString(R.string.tile_label)
                tile.subtitle = "No mobile data SIM"
                tile.state = Tile.STATE_UNAVAILABLE
            }
            is Status.Error -> setup(tile, status.message)
        }
        tile.updateTile()
    }

    private fun setup(tile: Tile, subtitle: String) {
        tile.label = "4G/5G"
        tile.subtitle = subtitle
        tile.state = Tile.STATE_INACTIVE
    }

    private fun openActivity(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
