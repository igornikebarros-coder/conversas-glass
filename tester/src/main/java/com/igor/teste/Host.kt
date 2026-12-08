package com.igor.teste

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.LinearLayout

/** Hospeda os widgets do Conversas Glass para teste/screenshot. extra "claro"=true usa fundo claro. */
class Host : Activity() {
    private lateinit var host: AppWidgetHost
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        host = AppWidgetHost(this, 77)
        val m = AppWidgetManager.getInstance(this)
        val claro = intent.getBooleanExtra("claro", false)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(40, 140, 40, 40)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                if (claro) intArrayOf(Color.rgb(250, 228, 205), Color.rgb(214, 226, 245), Color.rgb(240, 200, 215))
                else intArrayOf(Color.rgb(200, 120, 70), Color.rgb(60, 50, 80), Color.rgb(20, 40, 70)))
        }
        val d = resources.displayMetrics.density
        fun add(parent: LinearLayout, cls: String, w: Int, h: Int, ml: Int = 0) {
            val cn = ComponentName("com.igor.conversasglass", "com.igor.conversasglass.$cls")
            val sp = getSharedPreferences("h", MODE_PRIVATE)
            var id = sp.getInt(cls, -1)
            if (id < 0 || m.getAppWidgetInfo(id) == null) {
                id = host.allocateAppWidgetId()
                if (!m.bindAppWidgetIdIfAllowed(id, cn)) return
                sp.edit().putInt(cls, id).apply()
            }
            val info = m.getAppWidgetInfo(id)
            val v = host.createView(applicationContext, id, info)
            v.updateAppWidgetSize(Bundle(), w, h, w, h)
            parent.addView(v, LinearLayout.LayoutParams((w * d).toInt(), (h * d).toInt()).apply { leftMargin = (ml * d).toInt(); bottomMargin = (16 * d).toInt() })
        }
        val row = LinearLayout(this)
        root.addView(row)
        add(row, "WidgetContato", 170, 170)
        add(row, "WidgetCarrossel", 170, 170, 12)
        add(root, "WidgetLista", 352, 250)
        setContentView(root)
    }
    override fun onStart() { super.onStart(); host.startListening() }
    override fun onStop() { super.onStop(); host.stopListening() }
    override fun onDestroy() { super.onDestroy() }
}
