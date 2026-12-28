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
    private lateinit var main: TvView
    private lateinit var second: TvView
    private lateinit var bar: LinearLayout
    private lateinit var status: TextView
    private var idxMain = 0
    private var idxSecond = 1
    private var sideBySide = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tm = getSystemService(TV_INPUT_SERVICE) as TvInputManager
        inputs = tm.tvInputList.filter { it.isPassthroughInput }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        main = TvView(this)
        second = TvView(this).apply { setZOrderMediaOverlay(true) }
        root.addView(main)
        root.addView(second)

        status = TextView(this).apply { setTextColor(Color.WHITE); textSize = 16f; setPadding(24, 8, 24, 8) }
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xCC000000.toInt())
            addView(status)
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(btn("Entrada principal") { idxMain = next(idxMain); tuneAll() })
                addView(btn("Entrada 2") { idxSecond = next(idxSecond); tuneAll() })
                addView(btn("Modo PiP / Lado a lado") { sideBySide = !sideBySide; layoutViews() })
                addView(btn("Intercambiar") { val t = idxMain; idxMain = idxSecond; idxSecond = t; tuneAll() })
                addView(btn("Ocultar (Menu)") { bar.visibility = View.GONE })
            })
        }
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        layoutViews()
        if (inputs.isEmpty()) status.text = "No se encontraron entradas HDMI accesibles para apps."
    }

    private fun btn(text: String, onClick: () -> Unit) =
        Button(this).apply { this.text = text; setOnClickListener { onClick() } }

    private fun next(i: Int) = if (inputs.isEmpty()) 0 else (i + 1) % inputs.size

    private fun layoutViews() {
        val w = resources.displayMetrics.widthPixels
        val h = resources.displayMetrics.heightPixels
        if (sideBySide) {
            val vw = w / 2
            val vh = vw * 9 / 16
            main.layoutParams = FrameLayout.LayoutParams(vw, vh, Gravity.START or Gravity.CENTER_VERTICAL)
            second.layoutParams = FrameLayout.LayoutParams(vw, vh, Gravity.END or Gravity.CENTER_VERTICAL)
        } else {
            main.layoutParams = FrameLayout.LayoutParams(-1, -1)
            second.layoutParams = FrameLayout.LayoutParams(w / 3, h / 3, Gravity.TOP or Gravity.END)
                .apply { setMargins(0, 32, 32, 0) }
        }
        main.requestLayout(); second.requestLayout()
    }

    private fun tuneAll() {
        if (inputs.isEmpty()) return
        val a = inputs[idxMain % inputs.size]
        val b = inputs[idxSecond % inputs.size]
        main.tune(a.id, TvContract.buildChannelUriForPassthroughInput(a.id))
        second.tune(b.id, TvContract.buildChannelUriForPassthroughInput(b.id))
        status.text = "Principal: ${a.loadLabel(this)}   |   Segunda: ${b.loadLabel(this)}"
    }

    override fun onStart() { super.onStart(); tuneAll() }
    override fun onStop() { super.onStop(); main.reset(); second.reset() }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            bar.visibility = if (bar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
