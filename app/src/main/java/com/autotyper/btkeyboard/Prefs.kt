package com.autotyper.btkeyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A single configurable phrase button. */
data class PhraseButton(
    var label: String,
    var phrase: String,
    var enter: Boolean
)

/** Simple SharedPreferences-backed store — no external dependencies. */
object Prefs {
    private const val FILE = "autotyper_prefs"
    private const val KEY_BUTTONS = "buttons"
    private const val KEY_LAST_DEVICE = "last_device"

    const val MIN_BUTTONS = 2
    const val MAX_BUTTONS = 6

    private fun sp(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun loadButtons(context: Context): MutableList<PhraseButton> {
        val raw = sp(context).getString(KEY_BUTTONS, null) ?: return defaults()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<PhraseButton>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    PhraseButton(
                        o.optString("label", "Button ${i + 1}"),
                        o.optString("phrase", ""),
                        o.optBoolean("enter", false)
                    )
                )
            }
            if (list.isEmpty()) defaults() else list
        } catch (e: Exception) {
            defaults()
        }
    }

    fun saveButtons(context: Context, buttons: List<PhraseButton>) {
        val arr = JSONArray()
        for (b in buttons) {
            arr.put(
                JSONObject()
                    .put("label", b.label)
                    .put("phrase", b.phrase)
                    .put("enter", b.enter)
            )
        }
        sp(context).edit().putString(KEY_BUTTONS, arr.toString()).apply()
    }

    fun lastDevice(context: Context): String? =
        sp(context).getString(KEY_LAST_DEVICE, null)

    fun setLastDevice(context: Context, address: String?) {
        sp(context).edit().putString(KEY_LAST_DEVICE, address).apply()
    }

    private fun defaults(): MutableList<PhraseButton> = mutableListOf(
        PhraseButton("Greeting", "Hello there!", false),
        PhraseButton("Email", "you@example.com", false)
    )
}
