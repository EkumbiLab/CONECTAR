package com.ekumbilab.conectar.keyboard

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.PopupMenu
import com.ekumbilab.conectar.translate.DailyLimitException
import com.ekumbilab.conectar.translate.Direction
import com.ekumbilab.conectar.translate.LanguageNotSupportedOfflineException
import com.ekumbilab.conectar.translate.Languages
import com.ekumbilab.conectar.translate.Tone
import com.ekumbilab.conectar.translate.TranslationRequest
import com.ekumbilab.conectar.translate.TranslatorProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ConectarKeyboardService : InputMethodService(), KeyboardView.Listener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var translateJob: Job? = null
    private lateinit var prefs: KeyboardPrefs
    private var view: KeyboardView? = null

    /** Texto antes da última tradução, para o botão Desfazer. */
    private var lastOriginal: String? = null
    private var fieldIsSensitive = false

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
    }

    override fun onCreateInputView(): View = KeyboardView(this, this).also {
        view = it
        refreshBar()
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        fieldIsSensitive = !FieldGuard.isTranslatable(info.inputType)
        lastOriginal = null
        view?.setPage(Page.LETTERS)
        refreshBar()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        translateJob?.cancel()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    // ---- Teclas ----

    override fun onText(text: String) {
        currentInputConnection?.commitText(text, 1)
        lastOriginal = null
        view?.clearShift()
        refreshUndo()
    }

    override fun onSpecial(special: Special) {
        val ic = currentInputConnection ?: return
        when (special) {
            Special.SHIFT -> view?.toggleShift()
            Special.SYMBOLS -> view?.setPage(Page.SYMBOLS)
            Special.LETTERS -> view?.setPage(Page.LETTERS)
            Special.SPACE -> ic.commitText(" ", 1)
            Special.BACKSPACE -> {
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) ic.commitText("", 1)
                else ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)).also {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
                }
            }
            Special.ENTER -> {
                val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
                    ?: EditorInfo.IME_ACTION_NONE
                val noEnterAction = (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
                if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED && !noEnterAction) {
                    ic.performEditorAction(action)
                } else {
                    ic.commitText("\n", 1)
                }
            }
            Special.NEXT_KEYBOARD -> {
                if (!switchToNextInputMethod(false)) {
                    getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                        ?.showInputMethodPicker()
                }
            }
        }
        if (special == Special.SPACE || special == Special.BACKSPACE) {
            lastOriginal = null
            refreshUndo()
        }
    }

    // ---- Barra do Conectar ----

    override fun onLanguageClick(anchor: View) {
        val menu = PopupMenu(this, anchor)
        Languages.all.forEachIndexed { i, lang -> menu.menu.add(0, i, i, lang.name) }
        menu.setOnMenuItemClickListener { item ->
            prefs.targetLang = Languages.all[item.itemId].code
            refreshBar()
            true
        }
        menu.show()
    }

    override fun onToneClick(anchor: View) {
        val menu = PopupMenu(this, anchor)
        Tone.entries.forEachIndexed { i, tone -> menu.menu.add(0, i, i, toneLabel(tone)) }
        menu.setOnMenuItemClickListener { item ->
            prefs.tone = Tone.entries[item.itemId]
            refreshBar()
            true
        }
        menu.show()
    }

    override fun onTranslateClick() {
        val v = view ?: return
        if (fieldIsSensitive) {
            v.setStatus(getString(R.string.tk_protegido))
            return
        }
        val ic = currentInputConnection ?: return
        val field = FieldText.of(ic.getTextBeforeCursor(MAX_CHARS, 0), ic.getTextAfterCursor(MAX_CHARS, 0))
        if (field.isBlank) {
            v.setStatus(getString(R.string.tk_vazio))
            return
        }

        translateJob?.cancel()
        v.translateButton.isEnabled = false
        v.translateButton.text = getString(R.string.tk_a_traduzir)

        val translator = (application as? TranslatorProvider)?.translator
        if (translator == null) {
            v.setStatus(getString(R.string.tk_erro))
            refreshBar()
            return
        }

        translateJob = scope.launch {
            try {
                val result = translator.translate(
                    TranslationRequest(
                        text = field.full,
                        targetLang = prefs.targetLang,
                        tone = prefs.tone,
                        direction = Direction.ENVIADA,
                    )
                )
                val conn = currentInputConnection
                if (conn != null) {
                    // Troca o texto todo do campo pela tradução, de uma só vez.
                    conn.beginBatchEdit()
                    val now = FieldText.of(conn.getTextBeforeCursor(MAX_CHARS, 0), conn.getTextAfterCursor(MAX_CHARS, 0))
                    conn.deleteSurroundingText(now.before.length, now.after.length)
                    conn.commitText(result.translation, 1)
                    conn.endBatchEdit()
                    lastOriginal = field.full
                }
                val retro = if (result.backTranslation.isNotBlank()) getString(R.string.tk_retro, result.backTranslation) else ""
                val notes = result.notes.joinToString(" · ")
                v.setStatus(listOf(retro, notes).filter { it.isNotBlank() }.joinToString("\n"))
            } catch (e: DailyLimitException) {
                v.setStatus(getString(R.string.tk_limite))
            } catch (e: LanguageNotSupportedOfflineException) {
                v.setStatus(getString(R.string.tk_sem_offline))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                v.setStatus(getString(R.string.tk_erro))
            } finally {
                refreshBar(keepStatus = true)
            }
        }
    }

    override fun onUndoClick() {
        val original = lastOriginal ?: return
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        val now = FieldText.of(ic.getTextBeforeCursor(MAX_CHARS, 0), ic.getTextAfterCursor(MAX_CHARS, 0))
        ic.deleteSurroundingText(now.before.length, now.after.length)
        ic.commitText(original, 1)
        ic.endBatchEdit()
        lastOriginal = null
        view?.setStatus(getString(R.string.tk_desfeito))
        refreshUndo()
    }

    // ---- Estado da barra ----

    private fun refreshBar(keepStatus: Boolean = false) {
        val v = view ?: return
        v.languageButton.text = "${Languages.find(prefs.targetLang)?.name ?: prefs.targetLang} ▾"
        v.toneButton.text = "${toneLabel(prefs.tone)} ▾"
        v.translateButton.text = getString(R.string.tk_traduzir)
        v.translateButton.isEnabled = !fieldIsSensitive
        v.translateButton.alpha = if (fieldIsSensitive) 0.4f else 1f
        v.undoButton.text = getString(R.string.tk_desfazer)
        if (!keepStatus) {
            v.setStatus(getString(if (fieldIsSensitive) R.string.tk_protegido else R.string.tk_escreva))
        }
        refreshUndo()
    }

    private fun refreshUndo() {
        view?.undoButton?.visibility = if (lastOriginal != null) View.VISIBLE else View.GONE
    }

    private fun toneLabel(tone: Tone): String = getString(
        when (tone) {
            Tone.NEUTRO -> R.string.tom_neutro
            Tone.FORMAL -> R.string.tom_formal
            Tone.CASUAL -> R.string.tom_casual
            Tone.CARINHOSO -> R.string.tom_carinhoso
            Tone.COMERCIAL -> R.string.tom_comercial
        }
    )

    companion object {
        private const val MAX_CHARS = 4000
    }
}
