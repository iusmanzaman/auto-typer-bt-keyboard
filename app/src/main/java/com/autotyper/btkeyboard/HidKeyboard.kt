package com.autotyper.btkeyboard

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.Executors

private const val TAG = "AutoTyperHID"

/**
 * Turns the phone into a Bluetooth HID keyboard using the HID Device profile
 * (BluetoothHidDevice, API 28+). Registers a standard 8-byte boot-keyboard
 * report and sends keystrokes to a connected host (e.g. a Windows laptop).
 */
@SuppressLint("MissingPermission")
class HidKeyboard(private val context: Context) {

    interface Listener {
        fun onStatus(message: String)
        fun onRegistered(registered: Boolean)
        fun onConnectionChanged(device: BluetoothDevice?, connected: Boolean)
    }

    var listener: Listener? = null

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    private var proxy: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    @Volatile private var appRegistered = false

    /** If set, auto-connect to this bonded device's address once registered. */
    var autoConnectAddress: String? = null

    val connectedDevice: BluetoothDevice? get() = host
    val isConnected: Boolean get() = host != null
    val isRegistered: Boolean get() = appRegistered

    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    // ---- Standard boot keyboard HID report descriptor (8-byte report, no report id) ----
    private val reportDescriptor = byteArrayOf(
        0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
        0x09.toByte(), 0x06.toByte(),       // Usage (Keyboard)
        0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
        0x19.toByte(), 0xE0.toByte(),       //   Usage Minimum (Left Control)
        0x29.toByte(), 0xE7.toByte(),       //   Usage Maximum (Right GUI)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
        0x95.toByte(), 0x08.toByte(),       //   Report Count (8)
        0x81.toByte(), 0x02.toByte(),       //   Input (Data, Var, Abs) -> modifier byte
        0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x81.toByte(), 0x01.toByte(),       //   Input (Const) -> reserved byte
        0x95.toByte(), 0x06.toByte(),       //   Report Count (6)
        0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
        0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
        0x25.toByte(), 0x65.toByte(),       //   Logical Maximum (101)
        0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
        0x19.toByte(), 0x00.toByte(),       //   Usage Minimum (0)
        0x29.toByte(), 0x65.toByte(),       //   Usage Maximum (101)
        0x81.toByte(), 0x00.toByte(),       //   Input (Data, Array) -> 6 key slots
        0xC0.toByte()                        // End Collection
    )

    private val sdp = BluetoothHidDeviceAppSdpSettings(
        "Auto Typer Keyboard",
        "Auto Typer Bluetooth keyboard",
        "AutoTyper",
        BluetoothHidDevice.SUBCLASS1_KEYBOARD,
        reportDescriptor
    )

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.d(TAG, "onAppStatusChanged registered=$registered plugged=${pluggedDevice.safeName()}")
            appRegistered = registered
            if (registered) {
                // Log every bonded device and its current HID connection state.
                val p = proxy
                for (d in bondedDevices()) {
                    val st = try { p?.getConnectionState(d) } catch (e: Exception) { -1 }
                    Log.d(TAG, "bonded: ${d.safeName()} [${d.address}] hidState=$st")
                }
                val target = autoConnectAddress
                if (target != null && host == null) {
                    val dev = bondedDevices().firstOrNull { it.address == target }
                    if (dev != null) {
                        Log.d(TAG, "auto-connect to $target")
                        io.execute { p?.connect(dev) }
                    }
                }
            }
            main.post {
                listener?.onRegistered(registered)
                listener?.onStatus(if (registered) "HID registered — ready to pair/connect" else "HID unregistered")
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            Log.d(TAG, "onConnectionStateChanged device=${device.safeName()} state=$state")
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    host = device
                    main.post {
                        listener?.onConnectionChanged(device, true)
                        listener?.onStatus("Connected to ${device.safeName()}")
                    }
                }
                BluetoothProfile.STATE_CONNECTING ->
                    main.post { listener?.onStatus("Connecting to ${device.safeName()}...") }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (host == device || host == null) host = null
                    main.post {
                        listener?.onConnectionChanged(device, false)
                        listener?.onStatus("Disconnected from ${device.safeName()}")
                    }
                }
            }
        }
    }

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profileType: Int, p: BluetoothProfile?) {
            if (profileType != BluetoothProfile.HID_DEVICE) return
            proxy = p as? BluetoothHidDevice
            val ok = proxy?.registerApp(sdp, null, null, io, callback) ?: false
            Log.d(TAG, "onServiceConnected HID_DEVICE proxy=${proxy != null} registerApp=$ok")
            main.post { listener?.onStatus(if (ok) "Registering HID profile..." else "registerApp() failed") }
        }

        override fun onServiceDisconnected(profileType: Int) {
            if (profileType == BluetoothProfile.HID_DEVICE) {
                Log.d(TAG, "onServiceDisconnected HID_DEVICE")
                proxy = null
                host = null
                appRegistered = false
                main.post {
                    listener?.onConnectionChanged(null, false)
                    listener?.onStatus("Bluetooth reset — tap 'Register / reconnect'")
                }
            }
        }
    }

    fun start() {
        val a = adapter
        if (a == null) { listener?.onStatus("No Bluetooth adapter"); return }
        if (!a.isEnabled) { listener?.onStatus("Please turn on Bluetooth"); return }
        val ok = a.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE)
        Log.d(TAG, "start(): getProfileProxy=$ok")
        if (!ok) listener?.onStatus("getProfileProxy(HID_DEVICE) failed")
    }

    /** Recover registration if the BT stack reset (e.g. after unpair/toggle). */
    fun ensureRegistered() {
        val a = adapter
        if (a == null || !a.isEnabled) { listener?.onStatus("Please turn on Bluetooth"); return }
        val p = proxy
        when {
            p == null -> { Log.d(TAG, "ensureRegistered: proxy null -> start()"); start() }
            !appRegistered -> {
                val ok = p.registerApp(sdp, null, null, io, callback)
                Log.d(TAG, "ensureRegistered: re-registerApp=$ok")
                listener?.onStatus(if (ok) "Registering HID profile..." else "re-registerApp failed")
            }
            else -> Log.d(TAG, "ensureRegistered: already registered")
        }
    }

    fun stop() {
        try { proxy?.unregisterApp() } catch (_: Exception) {}
        try { adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy) } catch (_: Exception) {}
        proxy = null
        host = null
        appRegistered = false
    }

    fun bondedDevices(): List<BluetoothDevice> = adapter?.bondedDevices?.toList() ?: emptyList()

    fun connect(device: BluetoothDevice) {
        val p = proxy
        if (p == null) { listener?.onStatus("Not registered yet"); return }
        listener?.onStatus("Requesting connect to ${device.safeName()}...")
        io.execute {
            val r = p.connect(device)
            Log.d(TAG, "connect(${device.safeName()}) returned $r")
        }
    }

    fun connectByAddress(address: String) {
        val dev = bondedDevices().firstOrNull { it.address == address }
        if (dev != null) connect(dev) else listener?.onStatus("Device $address not paired")
    }

    fun disconnect() {
        val d = host ?: return
        io.execute { proxy?.disconnect(d) }
    }

    /** Send a single character as a press+release. */
    fun typeChar(c: Char) {
        val dev = host ?: run { listener?.onStatus("Not connected"); return }
        io.execute { sendOne(dev, c) }
    }

    /** Type a whole phrase, character by character. */
    fun typeText(text: String) {
        val dev = host ?: run { listener?.onStatus("Not connected"); return }
        io.execute {
            for (c in text) sendOne(dev, c)
        }
    }

    /** Type a phrase and optionally press Enter afterwards. */
    fun typePhrase(text: String, pressEnter: Boolean) {
        val dev = host ?: run { listener?.onStatus("Not connected — open Connection"); return }
        io.execute {
            for (c in text) sendOne(dev, c)
            if (pressEnter) sendOne(dev, '\n')
        }
    }

    private fun sendOne(dev: BluetoothDevice, c: Char) {
        val key = charToKey(c) ?: return
        val (modifier, usage) = key
        val press = byteArrayOf(modifier, 0, usage, 0, 0, 0, 0, 0)
        val release = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0)
        proxy?.sendReport(dev, 0, press)
        sleep(12)
        proxy?.sendReport(dev, 0, release)
        sleep(12)
    }

    private fun sleep(ms: Long) = try { Thread.sleep(ms) } catch (_: InterruptedException) {}

    private fun BluetoothDevice?.safeName(): String =
        try { this?.name ?: this?.address ?: "device" } catch (_: SecurityException) { "device" }

    companion object {
        private const val SHIFT = 0x02.toByte()

        /** Maps a character to (modifier, HID usage id) for a US keyboard layout. */
        fun charToKey(c: Char): Pair<Byte, Byte>? {
            val z: Byte = 0
            return when (c) {
                in 'a'..'z' -> z to (0x04 + (c - 'a')).toByte()
                in 'A'..'Z' -> SHIFT to (0x04 + (c - 'A')).toByte()
                in '1'..'9' -> z to (0x1E + (c - '1')).toByte()
                '0' -> z to 0x27.toByte()
                ' ' -> z to 0x2C.toByte()
                '\n' -> z to 0x28.toByte()   // Enter
                '\t' -> z to 0x2B.toByte()   // Tab
                '-' -> z to 0x2D.toByte();   '_' -> SHIFT to 0x2D.toByte()
                '=' -> z to 0x2E.toByte();   '+' -> SHIFT to 0x2E.toByte()
                '[' -> z to 0x2F.toByte();   '{' -> SHIFT to 0x2F.toByte()
                ']' -> z to 0x30.toByte();   '}' -> SHIFT to 0x30.toByte()
                '\\' -> z to 0x31.toByte();  '|' -> SHIFT to 0x31.toByte()
                ';' -> z to 0x33.toByte();   ':' -> SHIFT to 0x33.toByte()
                '\'' -> z to 0x34.toByte();  '"' -> SHIFT to 0x34.toByte()
                '`' -> z to 0x35.toByte();   '~' -> SHIFT to 0x35.toByte()
                ',' -> z to 0x36.toByte();   '<' -> SHIFT to 0x36.toByte()
                '.' -> z to 0x37.toByte();   '>' -> SHIFT to 0x37.toByte()
                '/' -> z to 0x38.toByte();   '?' -> SHIFT to 0x38.toByte()
                '!' -> SHIFT to 0x1E.toByte()
                '@' -> SHIFT to 0x1F.toByte()
                '#' -> SHIFT to 0x20.toByte()
                '$' -> SHIFT to 0x21.toByte()
                '%' -> SHIFT to 0x22.toByte()
                '^' -> SHIFT to 0x23.toByte()
                '&' -> SHIFT to 0x24.toByte()
                '*' -> SHIFT to 0x25.toByte()
                '(' -> SHIFT to 0x26.toByte()
                ')' -> SHIFT to 0x27.toByte()
                else -> null
            }
        }
    }
}
