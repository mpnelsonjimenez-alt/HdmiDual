package com.example.hdmidual

import android.app.Activity
import android.graphics.Color
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.media.tv.TvView
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var tm: TvInputManager
    private var inputs: List<TvInputInfo> = emptyList()
    private var tunerInfo: TvInputInfo? = null
    private lateinit var main: TvView
    private lateinit var second: TvView
    private lateinit var tdt: TvView
    private lateinit var bar: LinearLayout
    private lateinit var buttonsRow: LinearLayout
    private lateinit var status: TextView
    private var idxMain = 0
    private var idxSecond = 1
    private var sideBySide = false
    private var channelId = 1L
    private var audioIdx = 0
    private var tdtMsg = "TDT: sin iniciar"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tm = getSystemService(TV_INPUT_SERVICE) as TvInputManager
        inputs = tm.tvInputList.filter { it.isPassthroughInput }
        tunerInfo = tm.tvInputList.firstOrNull { it.type == TvInputInfo.TYPE_TUNER }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        main = TvView(this)
        second = TvView(this).apply { setZOrderMediaOverlay(true) }
        tdt = TvView(this).apply {
            setZOrderMediaOverlay(true)
            setCallback(object : TvView.TvInputCallback() {
                override fun onVideoAvailable(inputId: String) {
                    tdtMsg = "TDT OK (canal $channelId)"; updateStatus()
                }
                override fun onVideoUnavailable(inputId: String, reason: Int) {
                    tdtMsg = "TDT sin video, canal $channelId (motivo $reason)"; updateStatus()
                }
            })
        }
        root.addView(main)
        root.addView(second)
        root.addView(tdt)

        status = TextView(this).apply { setTextColor(Color.WHITE); textSize = 16f; setPadding(24, 8, 24, 8) }
        buttonsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(btn("Entrada 1") { idxMain = next(idxMain); tuneAll() })
            addView(btn("Entrada 2") { idxSecond = next(idxSecond); tuneAll() })
            addView(btn("Canal -") { if (channelId > 1) channelId--; tuneTdt() })
            addView(btn("Canal +") { channelId++; tuneTdt() })
            addView(btn("Modo") { sideBySide = !sideBySide; layoutViews() })
            addView(btn("Audio") { audioIdx = (audioIdx + 1) % 3; applyAudio(); updateStatus() })
            addView(btn("Cambiar") { val t = idxMain; idxMain = idxSecond; idxSecond = t; tuneAll() })
            addView(btn("Ocultar") { bar.visibility = View.GONE })
        }
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xCC000000.toInt())
            addView(status)
            addView(buttonsRow)
        }
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        layoutViews()
        if (inputs.isEmpty()) status.text = "No se encontraron entradas HDMI accesibles para apps."
        if (tunerInfo == null) tdtMsg = "TDT: no hay sintonizador"
        showBar()
    }

    private fun btn(text: String, onClick: () -> Unit) =
        Button(this).apply { this.text = text; setOnClickListener { onClick() } }

    private fun next(i: Int) = if (inputs.isEmpty()) 0 else (i + 1) % inputs.size

    private fun layoutViews() {
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels
        if (sideBySide) {
            val vw = w / 3
            val vh = vw * 9 / 16
            main.layoutParams = FrameLayout.LayoutParams(vw, vh, Gravity.START or Gravity.CENTER_VERTICAL)
            second.layoutParams = FrameLayout.LayoutParams(vw, vh, Gravity.CENTER)
            tdt.layoutParams = FrameLayout.LayoutParams(vw, vh, Gravity.END or Gravity.CENTER_VERTICAL)
        } else {
            val pw = w / 4
            val ph = pw * 9 / 16
            main.layoutParams = FrameLayout.LayoutParams(-1, -1)
            second.layoutParams = FrameLayout.LayoutParams(pw, ph, Gravity.TOP or Gravity.END)
                .apply { setMargins(0, 32, 32, 0) }
            tdt.layoutParams = FrameLayout.LayoutParams(pw, ph, Gravity.TOP or Gravity.END)
                .apply { setMargins(0, 32 + ph + 24, 32, 0) }
        }
        main.requestLayout(); second.requestLayout(); tdt.requestLayout()
    }

    private fun applyAudio() {
        main.setStreamVolume(if (audioIdx == 0) 1f else 0f)
        second.setStreamVolume(if (audioIdx == 1) 1f else 0f)
        tdt.setStreamVolume(if (audioIdx == 2) 1f else 0f)
    }

    private fun updateStatus() {
        val names = listOf("Entrada 1", "Entrada 2", "TDT")
        val a = if (inputs.isEmpty()) "-" else inputs[idxMain % inputs.size].loadLabel(this)
        val b = if (inputs.isEmpty()) "-" else inputs[idxSecond % inputs.size].loadLabel(this)
        status.text = "1: $a | 2: $b | $tdtMsg | Audio: ${names[audioIdx]}"
    }

    private fun tuneAll() {
        applyAudio()
        if (inputs.isNotEmpty()) {
            val a = inputs[idxMain % inputs.size]
            val b = inputs[idxSecond % inputs.size]
            main.tune(a.id, TvContract.buildChannelUriForPassthroughInput(a.id))
            second.tune(b.id, TvContract.buildChannelUriForPassthroughInput(b.id))
        }
        tuneTdt()
    }

    private fun tuneTdt() {
        val t = tunerInfo
        if (t == null) { updateStatus(); return }
        try {
            tdt.tune(t.id, TvContract.buildChannelUri(channelId))
            tdtMsg = "TDT: probando canal $channelId"
        } catch (e: Exception) {
            tdtMsg = "TDT bloqueada: ${e.javaClass.simpleName}"
        }
        updateStatus()
    }

    private fun showBar() {
        bar.visibility = View.VISIBLE
        buttonsRow.getChildAt(0).requestFocus()
    }

    override fun onStart() { super.onStart(); tuneAll() }
    override fun onStop() { super.onStop(); main.reset(); second.reset(); tdt.reset() }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val volumen = keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
                keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        if (volumen) return super.onKeyDown(keyCode, event)

        if (bar.visibility != View.VISIBLE) {
            if (keyCode == KeyEvent.KEYCODE_BACK) return super.onKeyDown(keyCode, event)
            showBar()
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BACK) {
            bar.visibility = View.GONE
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
