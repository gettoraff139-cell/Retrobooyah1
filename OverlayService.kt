package com.retrobooyah.overlay

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.min

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var visual: VisualView? = null
    private var controls: LinearLayout? = null
    private var fovLabel: TextView? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        visual = VisualView(this)

        val visualParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(visual, visualParams)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.argb(235, 18, 22, 30))
        }
        panel.addView(TextView(this).apply {
            text = "RETROBOOYAH · ANDROID PREVIEW"
            setTextColor(Color.WHITE); textSize = 14f
        })
        fun toggle(label: String, initial: Boolean, change: (Boolean) -> Unit) {
            var enabled = initial
            panel.addView(Button(this).apply {
                text = "$label: " + if (enabled) "ON" else "OFF"
                setOnClickListener {
                    enabled = !enabled
                    text = "$label: " + if (enabled) "ON" else "OFF"
                    change(enabled)
                }
            })
        }
        toggle("ESP boxes", true) { visual?.boxes = it; visual?.invalidate() }
        toggle("Player names", true) { visual?.names = it; visual?.invalidate() }
        toggle("Health bars", true) { visual?.health = it; visual?.invalidate() }
        toggle("FOV circle", true) { visual?.fov = it; visual?.invalidate() }

        fovLabel = TextView(this).apply {
            text = "FOV radius: 22%"
            setTextColor(Color.WHITE); textSize = 13f
            setPadding(4, 8, 4, 0)
        }
        panel.addView(fovLabel)
        panel.addView(SeekBar(this).apply {
            max = 45
            progress = 22
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    val v = value.coerceAtLeast(5)
                    visual?.fovRadius = v / 100f
                    visual?.invalidate()
                    fovLabel?.text = "FOV radius: $v%"
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        })
        panel.addView(TextView(this).apply {
            text = "Aim assist / head targeting: not connected to game data"
            setTextColor(Color.LTGRAY); textSize = 12f
            setPadding(4, 8, 4, 4)
        })
        panel.addView(Button(this).apply {
            text = "Close overlay"
            setOnClickListener { stopSelf() }
        })
        controls = panel
        val controlParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 14; y = 42 }
        wm.addView(panel, controlParams)
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    override fun onDestroy() {
        controls?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        visual?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        controls = null; visual = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}

private class VisualView(context: Context) : View(context) {
    var boxes = true
    var names = true
    var health = true
    var fov = true
    var fovRadius = .22f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (fov) {
            p.color = Color.argb(210, 40, 210, 255)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f
            c.drawCircle(w*.5f, h*.53f, min(w, h)*fovRadius, p)
        }
        // Fixed demonstration markers only; these are not live game entities.
        listOf(Sample(w*.30f, h*.42f, "SAMPLE_01", .82f),
               Sample(w*.68f, h*.48f, "SAMPLE_02", .46f)).forEach { s ->
            val r = RectF(s.x-42, s.y-76, s.x+42, s.y+76)
            if (boxes) {
                p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Color.GREEN
                c.drawRect(r, p)
            }
            if (names) {
                p.style = Paint.Style.FILL; p.color = Color.WHITE; p.textSize = 27f
                p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                c.drawText(s.name, r.left-10, r.top-12, p)
            }
            if (health) {
                p.color = Color.DKGRAY; p.style = Paint.Style.FILL
                c.drawRect(r.left, r.bottom+8, r.right, r.bottom+17, p)
                p.color = if (s.hp > .5f) Color.GREEN else Color.YELLOW
                c.drawRect(r.left, r.bottom+8, r.left+84*s.hp, r.bottom+17, p)
            }
        }
        p.style = Paint.Style.FILL; p.color = Color.WHITE; p.textSize = 18f
        c.drawText("PREVIEW ONLY · sample targets", 18f, h-24f, p)
    }
    private data class Sample(val x: Float, val y: Float, val name: String, val hp: Float)
}
