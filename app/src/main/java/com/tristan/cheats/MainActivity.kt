package com.tristan.cheats

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("settings", MODE_PRIVATE)
    }

    private lateinit var statusView: TextView
    private var rootInfo = "Root: checking…"

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(18).toFloat()
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int = Color.WHITE,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(38), dp(24), dp(30))
            setBackgroundColor(Color.rgb(9, 14, 26))
        }

        scroll.addView(column)

        column.addView(text("TRISTAN’S", 36f, bold = true))
        column.addView(
            text("CHEATS", 36f, Color.rgb(102, 242, 194), true)
        )
        column.addView(
            text(
                "BRAWL STARS  •  ARM64  •  v1.0",
                12f,
                Color.rgb(147, 158, 184)
            )
        )

        val keyCard = TextView(this).apply {
            text = "✓  KEY ACTIVE\nNo purchase needed"
            textSize = 17f
            setTextColor(Color.rgb(102, 242, 194))
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(20), dp(18), dp(20))
            background = rounded(Color.rgb(18, 52, 47))
        }

        val keyParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(26)
            bottomMargin = dp(18)
        }

        column.addView(keyCard, keyParams)

        statusView = text("", 14f, Color.rgb(190, 199, 218))
        column.addView(statusView)

        fun addToggle(
            title: String,
            key: String,
            defaultValue: Boolean
        ) {
            column.addView(Switch(this).apply {
                text = title
                textSize = 17f
                setTextColor(Color.WHITE)
                setPadding(0, dp(12), 0, dp(4))
                isChecked = prefs.getBoolean(key, defaultValue)

                setOnCheckedChangeListener { _, enabled ->
                    prefs.edit().putBoolean(key, enabled).apply()
                }
            })
        }

        addToggle("Aimbot", "aimbot", true)
        addToggle("Auto-dodge", "dodge", true)

        val launch = Button(this).apply {
            text = "SHOW FLOATING MENU"
            setTextColor(Color.rgb(9, 14, 26))
            backgroundTintList =
                ColorStateList.valueOf(Color.rgb(102, 242, 194))

            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )

                    Toast.makeText(
                        this@MainActivity,
                        "Allow display over other apps, then return here.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    val service =
                        Intent(this@MainActivity, CheatService::class.java)

                    if (Build.VERSION.SDK_INT >= 26) {
                        startForegroundService(service)
                    } else {
                        startService(service)
                    }

                    Toast.makeText(
                        this@MainActivity,
                        "Drag the TC bubble anywhere. Tap it to open the menu.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        val launchParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(22)
        }

        column.addView(launch, launchParams)

        column.addView(Button(this).apply {
            text = "STOP MENU"
            setOnClickListener {
                stopService(
                    Intent(this@MainActivity, CheatService::class.java)
                )
            }
        })

        column.addView(text(
            "\nThe overlay and native logic work without root. " +
            "Reading Brawl Stars memory normally requires root.\n\n" +
            "Live mode is currently DEMO. Current-version offsets and " +
            "the game adapter still need calibration.\n\n" +
            "Use an alternate account first. No cheat is ban-proof.",
            13f,
            Color.rgb(147, 158, 184)
        ))

        setContentView(scroll)
        refreshStatus()

        Thread {
            rootInfo = detectRoot()
            runOnUiThread { refreshStatus() }
        }.start()
    }

    private fun detectRoot(): String {
        return try {
            val process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()

            if (!process.waitFor(4, TimeUnit.SECONDS)) {
                process.destroy()
                "Root: check timed out"
            } else {
                val output =
                    process.inputStream.bufferedReader().readText()

                if (
                    process.exitValue() == 0 &&
                    output.contains("uid=0")
                ) {
                    "Root: available and granted"
                } else {
                    "Root: not found or not granted"
                }
            }
        } catch (_: Exception) {
            "Root: not found or not granted"
        }
    }

    private fun refreshStatus() {
        if (!::statusView.isInitialized) return

        statusView.text = buildString {
            append(rootInfo)
            append("\nOverlay permission: ")
            append(
                if (Settings.canDrawOverlays(this@MainActivity))
                    "granted"
                else
                    "needed"
            )
            append("\nNative engine: C++ aim + dodge")
            append("\nGame connector: DEMO — offsets unverified")
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }
}
