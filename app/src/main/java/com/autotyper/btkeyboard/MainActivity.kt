package com.autotyper.btkeyboard

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity(), HidKeyboard.Listener {

    private val hid: HidKeyboard get() = (application as App).keyboard

    private lateinit var statusPill: TextView
    private lateinit var buttonArea: LinearLayout

    private val reqPermissions = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        if (!hasBtPermissions()) requestBtPermissions()
    }

    override fun onResume() {
        super.onResume()
        hid.listener = this
        if (hasBtPermissions()) hid.ensureRegistered()
        rebuildButtons()
        refreshStatus()
    }

    // ---------------- UI ----------------

    private fun buildUi(): View {
        val pad = Ui.dp(this, 18f)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(pad, Ui.dp(this@MainActivity, 24f), pad, pad)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header row: title + nav pills
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(Ui.title(this, "Auto Typer").apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(Ui.outlinePill(this, "Edit") {
            startActivity(Intent(this, EditActivity::class.java))
        }.apply {
            (layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )).also { it.marginStart = Ui.dp(this@MainActivity, 8f); layoutParams = it }
        })
        root.addView(header)

        // Status pill (tap -> Connection)
        statusPill = TextView(this).apply {
            textSize = 14f
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            setPadding(Ui.dp(this@MainActivity, 16f), Ui.dp(this@MainActivity, 14f),
                Ui.dp(this@MainActivity, 16f), Ui.dp(this@MainActivity, 14f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(this@MainActivity, 16f) }
            setOnClickListener { openConnection() }
        }
        root.addView(statusPill)

        root.addView(Ui.caption(this, "Tap a tile to type it on your laptop  ·  long-press to edit").apply {
            (layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )).also { it.topMargin = Ui.dp(this@MainActivity, 14f); layoutParams = it }
        })

        buttonArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = Ui.dp(this@MainActivity, 10f) }
        }
        root.addView(buttonArea)

        return root
    }

    /** Rebuild the big phrase tiles in a 2-column grid that fills the screen. */
    private fun rebuildButtons() {
        buttonArea.removeAllViews()
        val buttons = Prefs.loadButtons(this)
        val rows = buttons.chunked(2)
        var colorIndex = 0
        for (rowItems in rows) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = Ui.rowParams(1f)
            }
            for (b in rowItems) {
                val color = Ui.TILES[colorIndex % Ui.TILES.size]; colorIndex++
                val tile = Ui.tile(this, tileLabel(b), color,
                    onClick = { sendPhrase(b) },
                    onLongClick = { startActivity(Intent(this, EditActivity::class.java)) })
                tile.layoutParams = Ui.cellParams(this, 1f)
                row.addView(tile)
            }
            if (rowItems.size == 1) row.addView(Ui.spacerCell(this))
            buttonArea.addView(row)
        }
    }

    private fun tileLabel(b: PhraseButton): String {
        val base = if (b.label.isNotBlank()) b.label
            else if (b.phrase.isNotBlank()) b.phrase else "(empty)"
        return base + if (b.enter) "\n⏎ Enter" else ""
    }

    private fun sendPhrase(b: PhraseButton) {
        if (!hid.isConnected) {
            Toast.makeText(this, "Not connected — opening Connection", Toast.LENGTH_SHORT).show()
            openConnection()
            return
        }
        if (b.phrase.isEmpty()) {
            Toast.makeText(this, "No phrase set — long-press to edit", Toast.LENGTH_SHORT).show()
            return
        }
        hid.typePhrase(b.phrase, b.enter)
        Toast.makeText(this, "Sent: ${b.label}", Toast.LENGTH_SHORT).show()
    }

    private fun openConnection() = startActivity(Intent(this, ConnectionActivity::class.java))

    private fun refreshStatus() {
        val connected = hid.isConnected
        val name = try { hid.connectedDevice?.name } catch (e: SecurityException) { null }
        val r = Ui.dp(this, 14f).toFloat()
        when {
            connected -> {
                statusPill.text = "● Connected to ${name ?: "laptop"}"
                statusPill.background = Ui.rounded(Ui.GREEN, r)
            }
            hid.isRegistered -> {
                statusPill.text = "○ Ready — tap to connect your laptop"
                statusPill.background = Ui.rounded(Ui.AMBER, r)
            }
            else -> {
                statusPill.text = "✕ Not ready — tap to set up connection"
                statusPill.background = Ui.rounded(Ui.RED, r)
            }
        }
    }

    // ---------------- Permissions ----------------

    private fun btPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE)
        else arrayOf()

    private fun hasBtPermissions(): Boolean =
        btPermissions().all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    private fun requestBtPermissions() {
        val perms = btPermissions()
        if (perms.isEmpty()) { hid.ensureRegistered(); return }
        requestPermissions(perms, reqPermissions)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == reqPermissions &&
            grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        ) {
            hid.ensureRegistered(); refreshStatus()
        } else {
            Toast.makeText(this, "Bluetooth permission denied", Toast.LENGTH_LONG).show()
        }
    }

    // ---------------- HidKeyboard.Listener ----------------

    override fun onStatus(message: String) { /* main screen is state-driven */ }

    override fun onRegistered(registered: Boolean) { runOnUiThread { refreshStatus() } }

    override fun onConnectionChanged(device: BluetoothDevice?, connected: Boolean) {
        if (connected && device != null) {
            hid.autoConnectAddress = device.address
            Prefs.setLastDevice(this, device.address)
        }
        runOnUiThread { refreshStatus() }
    }
}
