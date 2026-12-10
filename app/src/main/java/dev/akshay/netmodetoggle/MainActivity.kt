package dev.akshay.netmodetoggle

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.TileService
import android.app.StatusBarManager
import android.widget.Button
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

/** Setup screen: Shizuku status, permission request, and a manual switch for testing. */
class MainActivity : Activity() {

    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var statusText: TextView

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }
    private val binderListener = Shizuku.OnBinderReceivedListener { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.status)

        findViewById<Button>(R.id.grant).setOnClickListener { requestAccess() }
        findViewById<Button>(R.id.to4g).setOnClickListener { doWork { NetworkModeController.set(Mode.LTE) } }
        findViewById<Button>(R.id.to5g).setOnClickListener { doWork { NetworkModeController.set(Mode.NR) } }
        findViewById<Button>(R.id.addTile).setOnClickListener { addTile() }
        findViewById<Button>(R.id.openShizuku).setOnClickListener {
            val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
            startActivity(launch)
        }
        findViewById<Button>(R.id.openSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
        }

        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)

        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderListener)
        worker.shutdown()
        super.onDestroy()
    }

    private fun requestAccess() {
        when (NetworkModeController.shizukuStatus()) {
            Status.ShizukuNotRunning -> statusText.text = "Shizuku is not running. Open Shizuku and start it first."
            Status.ShizukuNoPermission -> Shizuku.requestPermission(42)
            else -> refresh()
        }
    }

    private fun doWork(action: () -> Status) {
        statusText.text = "Working…"
        worker.execute {
            val s = action()
            runOnUiThread { show(s) }
            TileService.requestListeningState(this, ComponentName(this, NetworkModeTileService::class.java))
        }
    }

    private fun refresh() {
        if (!worker.isShutdown) doWork { NetworkModeController.read() }
    }

    private fun show(s: Status) {
        statusText.text = when (s) {
            is Status.Ready -> "Ready ✓\n\nMobile data SIM: ${NetworkModeController.simLabel(this, s.subId)}\n" +
                "Current mode: ${s.mode.label}\n(allowed network bitmask 0x${s.mask.toString(16)})"
            Status.ShizukuNotRunning -> "Shizuku is not running.\nStart it from the Shizuku app (Wireless debugging), then come back."
            Status.ShizukuNoPermission -> "Shizuku is running. Tap \"Grant Shizuku access\"."
            Status.NoDataSim -> "No SIM is set for mobile data."
            is Status.Error -> "Error: ${s.message}"
        }
    }

    private fun addTile() {
        val sbm = getSystemService(StatusBarManager::class.java)
        sbm.requestAddTileService(
            ComponentName(this, NetworkModeTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_tile),
            mainExecutor
        ) { }
    }
}
