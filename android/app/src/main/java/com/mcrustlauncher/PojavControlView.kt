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

    private fun evalPojavPos(expr: String?, screenSize: Int, fallback: Float): Float {
        if (expr.isNullOrBlank()) return fallback
        val clean = expr
            .replace("\${screen_width}", screenSize.toString())
            .replace("\${screen_height}", screenSize.toString())
            .replace(" ", "")

        return try {
            when {
                clean.contains("*") -> {
                    val p = clean.split("*")
                    p[0].toFloat() * p[1].toFloat()
                }
                clean.contains("/") -> {
                    val p = clean.split("/")
                    p[0].toFloat() / p[1].toFloat()
                }
                else -> clean.toFloat()
            }
        } catch (_: Throwable) {
            fallback
        }
    }

    fun loadFromPojavJson(jsonFile: File, onButtonPress: (String) -> Unit): Int {
        removeAllViews()
        if (!jsonFile.exists()) return 0

        val root = JSONObject(jsonFile.readText())
        val list = root.optJSONArray("mControlDataList") ?: return 0

        val dm = resources.displayMetrics
        val sw = dm.widthPixels
        val sh = dm.heightPixels
        val density = dm.density
        var count = 0

        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val name = item.optString("name", "BTN")
            val wDp = item.optDouble("width", 50.0).toFloat()
            val hDp = item.optDouble("height", 50.0).toFloat()

            val xPx = evalPojavPos(item.optString("dynamicX"), sw, (40 + (i % 5) * 120).toFloat())
            val yPx = evalPojavPos(item.optString("dynamicY"), sh, (100 + (i / 5) * 120).toFloat())

            val btn = TextView(context).apply {
                text = name
                textSize = 11f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.argb(120, 40, 40, 40))
                    setStroke(2, Color.argb(180, 200, 200, 200))
                    cornerRadius = 10f
                }
                setOnClickListener { onButtonPress(name) }
            }

            val params = LayoutParams(
                (wDp * density).toInt().coerceIn(80, 300),
                (hDp * density).toInt().coerceIn(80, 300)
            ).apply {
                leftMargin = xPx.toInt().coerceIn(0, (sw - 90).coerceAtLeast(0))
                topMargin = yPx.toInt().coerceIn(0, (sh - 90).coerceAtLeast(0))
            }

            addView(btn, params)
            count++
        }
        return count
    }
}
