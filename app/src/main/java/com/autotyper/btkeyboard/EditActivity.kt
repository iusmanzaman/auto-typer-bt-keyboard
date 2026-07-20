package com.autotyper.btkeyboard

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class EditActivity : Activity() {

    private val model = mutableListOf<PhraseButton>()
    private val labelFields = mutableListOf<EditText>()
    private val phraseFields = mutableListOf<EditText>()
    private val enterChecks = mutableListOf<CheckBox>()

    private lateinit var countLabel: TextView
    private lateinit var editorContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model.addAll(Prefs.loadButtons(this))
        setContentView(buildUi())
        render()
    }

    private fun buildUi(): View {
        val pad = Ui.dp(this, 18f)
        val scroll = ScrollView(this).apply { setBackgroundColor(Ui.BG) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, Ui.dp(this@EditActivity, 24f), pad, pad)
        }

        root.addView(Ui.title(this, "Edit buttons"))

        // Count control row
        val countRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(this@EditActivity, 18f) }
        }
        countRow.addView(TextView(this).apply {
            text = "Buttons"
            textSize = 16f
            setTextColor(Ui.TEXT)
            setTypeface(Typeface.DEFAULT_BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        countRow.addView(counterButton("–") { changeCount(-1) })
        countLabel = TextView(this).apply {
            textSize = 20f
            setTextColor(Ui.TEXT)
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            setPadding(Ui.dp(this@EditActivity, 22f), 0, Ui.dp(this@EditActivity, 22f), 0)
        }
        countRow.addView(countLabel)
        countRow.addView(counterButton("+") { changeCount(1) })
        root.addView(countRow)

        editorContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(editorContainer)

        root.addView(Ui.pill(this, "Save", Ui.GREEN, Color.WHITE) { save() }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Ui.dp(this@EditActivity, 28f) }
        })

        scroll.addView(root)
        return scroll
    }

    private fun counterButton(label: String, onClick: () -> Unit): TextView {
        val size = Ui.dp(this, 44f)
        return TextView(this).apply {
            text = label
            textSize = 22f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = Ui.rippleBg(Ui.TILES[0], Ui.dp(this@EditActivity, 12f).toFloat())
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginStart = Ui.dp(this@EditActivity, 10f) }
            setOnClickListener { onClick() }
        }
    }

    private fun changeCount(delta: Int) {
        readIntoModel()
        val newSize = model.size + delta
        when {
            newSize < Prefs.MIN_BUTTONS ->
                Toast.makeText(this, "Minimum ${Prefs.MIN_BUTTONS} buttons", Toast.LENGTH_SHORT).show()
            newSize > Prefs.MAX_BUTTONS ->
                Toast.makeText(this, "Maximum ${Prefs.MAX_BUTTONS} buttons", Toast.LENGTH_SHORT).show()
            delta > 0 -> { model.add(PhraseButton("Button ${model.size + 1}", "", false)); render() }
            delta < 0 -> { model.removeAt(model.size - 1); render() }
        }
    }

    private fun render() {
        editorContainer.removeAllViews()
        labelFields.clear(); phraseFields.clear(); enterChecks.clear()
        countLabel.text = model.size.toString()

        model.forEachIndexed { i, b ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(Ui.dp(this@EditActivity, 18f), Ui.dp(this@EditActivity, 18f),
                    Ui.dp(this@EditActivity, 18f), Ui.dp(this@EditActivity, 18f))
                background = Ui.rounded(Ui.SURFACE, Ui.dp(this@EditActivity, 18f).toFloat())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = Ui.dp(this@EditActivity, 16f) }
            }

            // Colored header dot + title
            card.addView(TextView(this).apply {
                text = "BUTTON ${i + 1}"
                textSize = 12f
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextColor(Ui.TILES[i % Ui.TILES.size])
            })

            card.addView(fieldLabel("Label (shown on the tile)"))
            val labelEt = field(b.label, false)
            labelFields.add(labelEt); card.addView(labelEt)

            card.addView(fieldLabel("Phrase (typed to the laptop)"))
            val phraseEt = field(b.phrase, true)
            phraseFields.add(phraseEt); card.addView(phraseEt)

            val enterCb = CheckBox(this).apply {
                text = "Press Enter after typing"
                setTextColor(Ui.TEXT)
                buttonTintList = android.content.res.ColorStateList.valueOf(Ui.TILES[i % Ui.TILES.size])
                isChecked = b.enter
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = Ui.dp(this@EditActivity, 10f) }
            }
            enterChecks.add(enterCb); card.addView(enterCb)

            editorContainer.addView(card)
        }
    }

    private fun field(value: String, multiline: Boolean): EditText = EditText(this).apply {
        setText(value)
        setTextColor(Ui.TEXT)
        setHintTextColor(Ui.MUTED)
        textSize = 16f
        background = Ui.roundedStroke(Ui.SURFACE2, Ui.BORDER, Ui.dp(this@EditActivity, 1f), Ui.dp(this@EditActivity, 12f).toFloat())
        val p = Ui.dp(this@EditActivity, 12f)
        setPadding(p, p, p, p)
        inputType = if (multiline)
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        else InputType.TYPE_CLASS_TEXT
        if (multiline) minLines = 2
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = Ui.dp(this@EditActivity, 4f) }
    }

    private fun fieldLabel(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(Ui.MUTED)
        setPadding(0, Ui.dp(this@EditActivity, 14f), 0, 0)
    }

    private fun readIntoModel() {
        for (i in model.indices) {
            if (i < labelFields.size) {
                model[i] = PhraseButton(
                    labelFields[i].text.toString(),
                    phraseFields[i].text.toString(),
                    enterChecks[i].isChecked
                )
            }
        }
    }

    private fun save() {
        readIntoModel()
        Prefs.saveButtons(this, model)
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        finish()
    }
}
