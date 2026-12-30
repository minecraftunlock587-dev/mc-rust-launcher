package com.mcrustlauncher

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import org.json.JSONObject
import java.io.File

class PojavControlView(context: Context) : FrameLayout(context) {

    private class MathParser(private val s: String) {
        private var pos = 0

        fun parse(): Double {
            val v = parseExpr()
            return v
        }

        private fun skipSpaces() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun parseExpr(): Double {
            var x = parseTerm()
            while (true) {
                skipSpaces()
                if (pos >= s.length) break
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> return x
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                skipSpaces()
                if (pos >= s.length) break
                when (s[pos]) {
                    '*' -> { pos++; x *= parseFactor() }
                    '/' -> {
                        pos++
                        val d = parseFactor()
                        x = if (d != 0.0) x / d else 0.0
                    }
                    else -> return x
                }
            }
            return x
        }

        private fun parseFactor(): Double {
            skipSpaces()
            if (pos >= s.length) return 0.0
            if (s[pos] == '+') { pos++; return parseFactor() }
            if (s[pos] == '-') { pos++; return -parseFactor() }

            if (s[pos] == '(') {
                pos++
                val x = parseExpr()
                skipSpaces()
                if (pos < s.length && s[pos] == ')') pos++
                return x
            }

            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            return if (pos > start) s.substring(start, pos).toDoubleOrNull() ?: 0.0 else 0.0
        }
    }

    private fun evalPojavExpr(
        expr: String?,
        sw: Float,
        sh: Float,
        btnW: Float,
        btnH: Float,
        margin: Float,
        fallback: Float
    ): Float {
        if (expr.isNullOrBlank()) return fallback
        val replaced = expr
            .replace("\${screen_width}", sw.toString())
            .replace("\${screen_height}", sh.toString())
            .replace("\${width}", btnW.toString())
            .replace("\${height}", btnH.toString())
            .replace("\${margin}", margin.toString())
            .replace("\${preferred_scale}", "1.0")
            .replace("\${right}", (sw - btnW).toString())
            .replace("\${bottom}", (sh - btnH).toString())
            .replace("dp", "")
            .replace("px", "")

        return try {
            val res = MathParser(replaced).parse().toFloat()
            if (res.isNaN() || res.isInfinite()) fallback else res
        } catch (_: Throwable) {
            fallback
        }
    }

    fun loadFromPojavJson(jsonFile: File, onButtonPress: (String) -> Unit): Int {
        removeAllViews()
        if (!jsonFile.exists()) return 0

        val root = JSONObject(jsonFile.readText())
        val list = root.optJSONArray("mControlDataList") ?: return 0
        val scaleFactor = (root.optDouble("scaledAt", 100.0) / 100.0).toFloat().coerceIn(0.5f, 2.0f)

        val dm = resources.displayMetrics
        val sw = (if (width > 0) width else dm.widthPixels).toFloat()
        val sh = (if (height > 0) height else dm.heightPixels).toFloat()
        val density = dm.density
        val marginPx = 2f * density
        var count = 0

        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val name = item.optString("name", "BTN")
            val wDp = item.optDouble("width", 50.0).toFloat()
            val hDp = item.optDouble("height", 50.0).toFloat()

            val btnW = (wDp * density * scaleFactor).coerceIn(48f, sw * 0.4f)
            val btnH = (hDp * density * scaleFactor).coerceIn(48f, sh * 0.4f)

            val xPx = evalPojavExpr(item.optString("dynamicX"), sw, sh, btnW, btnH, marginPx, 20f)
            val yPx = evalPojavExpr(item.optString("dynamicY"), sw, sh, btnW, btnH, marginPx, 20f)

            val btn = TextView(context).apply {
                text = name
                textSize = 11f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.argb(130, 35, 35, 35))
                    setStroke(2, Color.argb(180, 200, 200, 200))
                    cornerRadius = 8f
                }
                setOnClickListener { onButtonPress(name) }
            }

            val params = LayoutParams(btnW.toInt(), btnH.toInt()).apply {
                leftMargin = xPx.toInt().coerceIn(0, (sw - btnW).toInt().coerceAtLeast(0))
                topMargin = yPx.toInt().coerceIn(0, (sh - btnH).toInt().coerceAtLeast(0))
            }

            addView(btn, params)
            count++
        }
        return count
    }
}
