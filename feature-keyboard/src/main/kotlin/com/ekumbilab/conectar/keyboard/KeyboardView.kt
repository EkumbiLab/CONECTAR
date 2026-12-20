package com.ekumbilab.conectar.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

/**
 * Teclado desenhado com Views simples (mais leve e fiável num IME do que Compose).
 * Em cima: barra do Conectar (idioma, tom, Traduzir/Desfazer) e uma linha de estado.
 */
@SuppressLint("ViewConstructor", "SetTextI18n")
class KeyboardView(
    context: Context,
    private val listener: Listener,
) : LinearLayout(context) {

    interface Listener {
        fun onText(text: String)
        fun onSpecial(special: Special)
        fun onLanguageClick(anchor: View)
        fun onToneClick(anchor: View)
        fun onTranslateClick()
        fun onUndoClick()
    }

    private val bg = Color.parseColor("#E8EBF0")
    private val keyColor = Color.WHITE
    private val actionKeyColor = Color.parseColor("#C9D0DA")
    private val accent = Color.parseColor("#1B5FD9")

    val languageButton: Button
    val toneButton: Button
    val translateButton: Button
    val undoButton: Button
    private val statusView: TextView
    private val keysContainer: LinearLayout

    var page = Page.LETTERS
        private set
    var shifted = false
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var accentPopup: PopupWindow? = null

    init {
        orientation = VERTICAL
        setBackgroundColor(bg)
        setPadding(dp(4), dp(4), dp(4), dp(6))

        val bar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        languageButton = barButton("EN ▾", false).also { bar.addView(it, barParams(1.1f)) }
        toneButton = barButton("Tom ▾", false).also { bar.addView(it, barParams(1.2f)) }
        undoButton = barButton("", false).also {
            it.visibility = GONE
            bar.addView(it, barParams(1f))
        }
        translateButton = barButton("", true).also { bar.addView(it, barParams(1.4f)) }
        addView(bar, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        languageButton.setOnClickListener { listener.onLanguageClick(it) }
        toneButton.setOnClickListener { listener.onToneClick(it) }
        translateButton.setOnClickListener { listener.onTranslateClick() }
        undoButton.setOnClickListener { listener.onUndoClick() }

        statusView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(Color.parseColor("#37474F"))
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        addView(statusView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        keysContainer = LinearLayout(context).apply { orientation = VERTICAL }
        addView(keysContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        renderKeys()
    }

    fun setStatus(text: String) {
        statusView.text = text
    }

    fun setPage(newPage: Page) {
        page = newPage
        shifted = false
        renderKeys()
    }

    fun toggleShift() {
        shifted = !shifted
        renderKeys()
    }

    fun clearShift() {
        if (shifted) {
            shifted = false
            renderKeys()
        }
    }

    private fun renderKeys() {
        keysContainer.removeAllViews()
        for (row in KeyLayouts.rows(page, shifted)) {
            val rowView = LinearLayout(context).apply { orientation = HORIZONTAL }
            for (key in row) {
                val (view, weight) = keyView(key)
                rowView.addView(view, LayoutParams(0, dp(46), weight).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) })
            }
            keysContainer.addView(rowView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun keyView(key: Key): Pair<View, Float> {
        val tv = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#1F2933"))
            isClickable = true
            isFocusable = false
        }
        return when (key) {
            is Key.Char -> {
                tv.text = key.text
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                tv.background = rounded(keyColor)
                tv.contentDescription = key.text
                tv.setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    listener.onText(key.text)
                }
                val variants = KeyLayouts.accentsFor(key.text)
                if (variants.isNotEmpty()) {
                    tv.setOnLongClickListener { anchor -> showAccents(anchor, variants); true }
                }
                tv to 1f
            }
            is Key.Action -> {
                tv.text = key.label
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (key.special == Special.SPACE) 14f else 17f)
                tv.background = rounded(if (key.special == Special.ENTER) accent else actionKeyColor)
                if (key.special == Special.ENTER) tv.setTextColor(Color.WHITE)
                tv.contentDescription = key.special.name
                if (key.special == Special.BACKSPACE) {
                    // Manter premido apaga continuamente.
                    val repeat = object : Runnable {
                        override fun run() {
                            listener.onSpecial(Special.BACKSPACE)
                            handler.postDelayed(this, 60)
                        }
                    }
                    tv.setOnTouchListener { v, e ->
                        when (e.action) {
                            MotionEvent.ACTION_DOWN -> {
                                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                listener.onSpecial(Special.BACKSPACE)
                                handler.postDelayed(repeat, 400)
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(repeat)
                        }
                        true
                    }
                } else {
                    tv.setOnClickListener {
                        it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        listener.onSpecial(key.special)
                    }
                }
                tv to key.weight
            }
        }
    }

    private fun showAccents(anchor: View, variants: List<String>) {
        accentPopup?.dismiss()
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            background = rounded(Color.WHITE)
            elevation = dp(6).toFloat()
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val popup = PopupWindow(row, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        variants.forEach { v ->
            row.addView(TextView(context).apply {
                text = v
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                setTextColor(Color.parseColor("#1F2933"))
                setOnClickListener {
                    listener.onText(v)
                    popup.dismiss()
                }
            }, LayoutParams(dp(40), dp(48)))
        }
        accentPopup = popup
        popup.showAsDropDown(anchor, 0, -anchor.height - dp(56))
    }

    private fun barButton(label: String, primary: Boolean) = Button(context).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = if (primary) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        setTextColor(if (primary) Color.WHITE else Color.parseColor("#1F2933"))
        background = rounded(if (primary) accent else Color.WHITE)
        setPadding(dp(6), 0, dp(6), 0)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        stateListAnimator = null
    }

    private fun barParams(weight: Float) =
        LayoutParams(0, dp(40), weight).apply { setMargins(dp(3), 0, dp(3), 0) }

    private fun rounded(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(8).toFloat()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacksAndMessages(null)
        accentPopup?.dismiss()
    }
}
