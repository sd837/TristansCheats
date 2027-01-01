package com.tristan.cheats

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class CheatService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var rootView: LinearLayout
    private lateinit var layoutParams: WindowManager.LayoutParams
    private lateinit var engineStatus: TextView

    private val prefs by lazy {
        getSharedPreferences("settings", MODE_PRIVATE)
    }

    private val handler = Handler(Looper.getMainLooper())

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(20).toFloat()
        }
    }

    private fun label(value: String, size: Float = 14f): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(Color.WHITE)
        }
    }

    override fun onCreate() {
        super.onCreate()
        startNotification()
        createOverlay()
        startDemoEngine()
    }

    private fun startNotification() {
        val channelId = "tristan_overlay"

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "Tristan’s Cheats",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        startForeground(
            71,
            builder
                .setContentTitle("Tristan’s Cheats")
                .setContentText("Floating menu is running")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build()
        )
    }

    private fun createOverlay() {
        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = rounded(Color.rgb(18, 23, 43))
            visibility = View.GONE
        }

        val bubble = TextView(this).apply {
            text = "TC"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(9, 14, 26))
            setTypeface(typeface, Typeface.BOLD)
            background = rounded(Color.rgb(102, 242, 194))

            setOnClickListener {
                panel.visibility =
                    if (panel.visibility == View.VISIBLE)
                        View.GONE
                    else
                        View.VISIBLE
            }
        }

        rootView.addView(
            bubble,
            LinearLayout.LayoutParams(dp(58), dp(58))
        )

        rootView.addView(
            panel,
            LinearLayout.LayoutParams(
                dp(320),
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        )

        panel.addView(label("TRISTAN’S CHEATS", 22f))

        panel.addView(
            label("KEY ACTIVE • NO PURCHASE NEEDED", 11f).apply {
                setTextColor(Color.rgb(102, 242, 194))
                setPadding(0, dp(4), 0, dp(12))
            }
        )

        fun addSwitch(
            title: String,
            key: String,
            defaultValue: Boolean
        ) {
            panel.addView(Switch(this).apply {
                text = title
                textSize = 16f
                setTextColor(Color.WHITE)
                isChecked = prefs.getBoolean(key, defaultValue)

                setOnCheckedChangeListener { _, enabled ->
                    prefs.edit().putBoolean(key, enabled).apply()
                }
            })
        }

        fun addSlider(
            title: String,
            key: String,
            min: Int,
            max: Int,
            defaultValue: Int
        ) {
            panel.addView(label(title, 13f))

            panel.addView(SeekBar(this).apply {
                this.max = max - min
                progress = prefs.getInt(key, defaultValue) - min

                setOnSeekBarChangeListener(
                    object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(
                            seekBar: SeekBar?,
                            value: Int,
                            fromUser: Boolean
                        ) {
                            prefs.edit()
                                .putInt(key, value + min)
                                .apply()
                        }

                        override fun onStartTrackingTouch(
                            seekBar: SeekBar?
                        ) {}

                        override fun onStopTrackingTouch(
                            seekBar: SeekBar?
                        ) {}
                    }
                )
            })
        }

        addSwitch("Aimbot", "aimbot", true)
        addSwitch("Auto-dodge", "dodge", true)
        addSlider("Aim FOV", "fov", 30, 180, 110)
        addSlider("Aim smoothing", "smooth", 0, 90, 35)
        addSlider("Dodge prediction", "horizon", 5, 20, 12)

        engineStatus = label("Native engine: starting…", 12f).apply {
            setTextColor(Color.rgb(147, 158, 184))
            setPadding(0, dp(12), 0, dp(8))
        }

        panel.addView(engineStatus)

        panel.addView(Button(this).apply {
            text = "HIDE MENU"
            setOnClickListener {
                panel.visibility = View.GONE
            }
        })

        panel.addView(Button(this).apply {
            text = "STOP OVERLAY"
            setOnClickListener {
                stopSelf()
            }
        })

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(20)
            y = dp(130)
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = layoutParams.x
                    startY = layoutParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                }

                MotionEvent.ACTION_MOVE -> {
                    layoutParams.x =
                        startX + (event.rawX - touchX).toInt()
                    layoutParams.y =
                        startY + (event.rawY - touchY).toInt()

                    windowManager.updateViewLayout(
                        rootView,
                        layoutParams
                    )
                }
            }
            false
        }

        windowManager.addView(rootView, layoutParams)
    }

    private fun startDemoEngine() {
        val targets = floatArrayOf(
            6f, 1f, 0f, 0f, 80f, 1f, 1f,
            4f, -2f, 0f, 0f, 50f, 1f, 1f
        )

        val projectiles = floatArrayOf(
            4f, 0f, -6f, 0.1f, 0.20f
        )

        val runnable = object : Runnable {
            override fun run() {
                val config = floatArrayOf(
                    if (prefs.getBoolean("aimbot", true)) 1f else 0f,
                    if (prefs.getBoolean("dodge", true)) 1f else 0f,
                    prefs.getInt("fov", 110).toFloat(),
                    12f,
                    prefs.getInt("smooth", 35) / 100f,
                    10f,
                    1.8f,
                    prefs.getInt("horizon", 12) / 10f,
                    0.45f,
                    0.25f
                )

                val result = NativeEngine.tick(
                    0.1f,
                    0f,
                    0f,
                    1f,
                    0f,
                    targets,
                    projectiles,
                    config
                )

                val aim =
                    if (result[0] > 0.5f) "locked" else "searching"

                val dodge =
                    if (result[4] > 0.5f) "active" else "clear"

                engineStatus.text =
                    "C++ ENGINE OK • DEMO\n" +
                    "Aim: $aim  •  Dodge: $dodge\n" +
                    "Live game adapter: unverified"

                handler.postDelayed(this, 250)
            }
        }

        handler.post(runnable)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)

        if (::rootView.isInitialized) {
            windowManager.removeView(rootView)
        }

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
