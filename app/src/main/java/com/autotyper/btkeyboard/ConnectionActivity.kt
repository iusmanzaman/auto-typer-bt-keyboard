package com.autotyper.btkeyboard

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ConnectionActivity : Activity(), HidKeyboard.Listener {

    private val hid: HidKeyboard get() = (application as App).keyboard

    private lateinit var statusPill: TextView
    private lateinit var deviceContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        hid.listener = this
        hid.ensureRegistered()
        rebuildDeviceList()
        refreshStatus()
    }

    private fun buildUi(): View {
        val pad = Ui.dp(this, 18f)
        val scroll = ScrollView(this).apply { setBackgroundColor(Ui.BG) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, Ui.dp(this@ConnectionActivity, 24f), pad, pad)
        }

        root.addView(Ui.title(this, "Connection"))

        statusPill = TextView(this).apply {
            textSize = 14f
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            setPadding(Ui.dp(this@ConnectionActivity, 16f), Ui.dp(this@ConnectionActivity, 14f),
                Ui.dp(this@ConnectionActivity, 16f), Ui.dp(this@ConnectionActivity, 14f))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(this@ConnectionActivity, 16f) }
        }
        root.addView(statusPill)

        root.addView(actionPill("Register / reconnect HID", Ui.TILES[4]) { hid.ensureRegistered(); rebuildDeviceList() })
        root.addView(actionPill("Make phone discoverable", Ui.TILES[5]) { requestDiscoverable() })
        root.addView(actionPill("Refresh paired devices", Ui.SURFACE2) { rebuildDeviceList() })
        root.addView(actionPill("Disconnect", Ui.RED) { hid.disconnect() })

        root.addView(Ui.caption(this, "PAIRED DEVICES — tap your laptop to connect").apply {
            (layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )).also { it.topMargin = Ui.dp(this@ConnectionActivity, 24f); it.bottomMargin = Ui.dp(this@ConnectionActivity, 4f); layoutParams = it }
        })

        deviceContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(deviceContainer)

        root.addView(Ui.caption(this, "First time? Remove any old pairing on BOTH sides, tap " +
            "\"Make phone discoverable\", then add this phone from your laptop's Bluetooth settings.").apply {
            (layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )).also { it.topMargin = Ui.dp(this@ConnectionActivity, 24f); layoutParams = it }
        })

        scroll.addView(root)
        return scroll
    }

    private fun actionPill(label: String, fill: Int, onClick: () -> Unit): TextView =
        Ui.pill(this, label, fill, android.graphics.Color.WHITE, onClick).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(this@ConnectionActivity, 12f) }
        }

    private fun rebuildDeviceList() {
        deviceContainer.removeAllViews()
        val devices = try { hid.bondedDevices() } catch (e: SecurityException) { emptyList() }
        if (devices.isEmpty()) {
            deviceContainer.addView(Ui.caption(this, "(no paired devices)"))
            return
        }
        for (d in devices) {
            val name = try { d.name ?: d.address } catch (e: SecurityException) { d.address }
            val connectedHere = hid.isConnected && hid.connectedDevice?.address == d.address
            val label = if (connectedHere) "● $name  (connected)" else name
            deviceContainer.addView(Ui.outlinePill(this, label) { hid.connect(d) }.apply {
                gravity = Gravity.CENTER
                if (connectedHere) background = GradientDrawable().apply {
                    setColor(Ui.GREEN); cornerRadius = Ui.dp(this@ConnectionActivity, 14f).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = Ui.dp(this@ConnectionActivity, 8f) }
            })
        }
    }

    private fun requestDiscoverable() {
        val i = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
        i.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
        startActivity(i)
    }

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
                statusPill.text = "○ HID registered — ready to pair/connect"
                statusPill.background = Ui.rounded(Ui.AMBER, r)
            }
            else -> {
                statusPill.text = "✕ Not registered — tap 'Register / reconnect HID'"
                statusPill.background = Ui.rounded(Ui.RED, r)
            }
        }
    }

    override fun onStatus(message: String) { runOnUiThread {
        statusPill.text = message
    } }

    override fun onRegistered(registered: Boolean) { runOnUiThread { rebuildDeviceList(); refreshStatus() } }

    override fun onConnectionChanged(device: BluetoothDevice?, connected: Boolean) {
        if (connected && device != null) {
            hid.autoConnectAddress = device.address
            Prefs.setLastDevice(this, device.address)
        }
        runOnUiThread { rebuildDeviceList(); refreshStatus() }
    }
}
