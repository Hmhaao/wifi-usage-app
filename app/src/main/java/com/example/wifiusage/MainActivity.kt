package com.example.wifiusage

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.min

class MainActivity : Activity() {

    private lateinit var usage: UsageHelper
    private lateinit var prefs: SharedPreferences
    private lateinit var permissionButton: Button
    private lateinit var todayText: TextView
    private lateinit var weekText: TextView
    private lateinit var cycleText: TextView
    private lateinit var quotaInput: EditText
    private lateinit var startDayInput: EditText
    private lateinit var quotaBar: ProgressBar
    private lateinit var quotaText: TextView
    private lateinit var topAppsText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        usage = UsageHelper(this)
        prefs = getSharedPreferences("settings", MODE_PRIVATE)

        permissionButton = findViewById(R.id.permissionButton)
        todayText = findViewById(R.id.todayText)
        weekText = findViewById(R.id.weekText)
        cycleText = findViewById(R.id.cycleText)
        quotaInput = findViewById(R.id.quotaInput)
        startDayInput = findViewById(R.id.startDayInput)
        quotaBar = findViewById(R.id.quotaBar)
        quotaText = findViewById(R.id.quotaText)
        topAppsText = findViewById(R.id.topAppsText)

        val savedQuota = prefs.getFloat(KEY_QUOTA_GB, 0f)
        if (savedQuota > 0f) {
            quotaInput.setText(if (savedQuota % 1f == 0f) savedQuota.toInt().toString() else savedQuota.toString())
        }
        startDayInput.setText(prefs.getInt(KEY_START_DAY, 1).toString())

        permissionButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        findViewById<Button>(R.id.saveButton).setOnClickListener { saveQuota() }
        findViewById<Button>(R.id.refreshButton).setOnClickListener { refresh() }
    }

    // Coming back from the Settings screen, the permission may now be on.
    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun saveQuota() {
        val quota = quotaInput.text.toString().toFloatOrNull()
        val startDay = startDayInput.text.toString().toIntOrNull()
        if (quota == null || quota < 0f || startDay == null || startDay !in 1..28) {
            Toast.makeText(this, R.string.invalid_input, Toast.LENGTH_LONG).show()
            return
        }
        prefs.edit()
            .putFloat(KEY_QUOTA_GB, quota)
            .putInt(KEY_START_DAY, startDay)
            .apply()
        refresh()
    }

    private fun refresh() {
        val hasAccess = usage.hasUsageAccess()
        permissionButton.visibility = if (hasAccess) View.GONE else View.VISIBLE
        if (!hasAccess) {
            todayText.text = getString(R.string.need_access)
            weekText.text = ""
            cycleText.text = ""
            quotaBar.progress = 0
            quotaText.text = ""
            topAppsText.text = ""
            return
        }

        // The usage queries can take a moment, so they run off the screen thread.
        val now = System.currentTimeMillis()
        val quotaGb = prefs.getFloat(KEY_QUOTA_GB, 0f)
        val startDay = prefs.getInt(KEY_START_DAY, 1)
        val cycleStart = Periods.startOfCycle(startDay)

        Thread {
            try {
                val today = usage.totalBytes(Periods.startOfToday(), now)
                val week = usage.totalBytes(Periods.startOfWeek(), now)
                val cycle = usage.totalBytes(cycleStart, now)
                val apps = usage.topApps(cycleStart, now, 5)
                runOnUiThread { showResults(today, week, cycle, startDay, quotaGb, apps) }
            } catch (e: Exception) {
                runOnUiThread { todayText.text = getString(R.string.read_error) }
            }
        }.start()
    }

    private fun showResults(
        today: Long,
        week: Long,
        cycle: Long,
        startDay: Int,
        quotaGb: Float,
        apps: List<Pair<String, Long>>
    ) {
        todayText.text = getString(R.string.today_value, formatBytes(today))
        weekText.text = getString(R.string.week_value, formatBytes(week))
        cycleText.text = getString(R.string.cycle_value, startDay, formatBytes(cycle))

        if (quotaGb <= 0f) {
            quotaBar.progress = 0
            quotaText.text = getString(R.string.quota_not_set)
        } else {
            val quotaBytes = (quotaGb * GB).toLong().coerceAtLeast(1L)
            val percent = cycle * 100 / quotaBytes
            quotaBar.progress = min(percent, 100L).toInt()
            // Green when there is room, orange when close to the limit, red when over.
            val barColor = when {
                percent >= 100 -> Color.parseColor("#C62828")
                percent >= 80 -> Color.parseColor("#EF6C00")
                else -> Color.parseColor("#2E7D32")
            }
            quotaBar.progressTintList = ColorStateList.valueOf(barColor)
            quotaText.text = if (cycle < quotaBytes) {
                getString(
                    R.string.quota_remaining,
                    formatBytes(quotaBytes - cycle),
                    formatBytes(quotaBytes),
                    percent
                )
            } else {
                getString(R.string.quota_over, formatBytes(cycle - quotaBytes))
            }
        }

        topAppsText.text = if (apps.isEmpty()) {
            getString(R.string.top_apps_none)
        } else {
            apps.joinToString("\n") { (name, bytes) -> "$name: ${formatBytes(bytes)}" }
        }
    }

    private fun formatBytes(bytes: Long): String =
        if (bytes >= GB) {
            getString(R.string.size_gb, bytes.toDouble() / GB)
        } else {
            getString(R.string.size_mb, bytes.toDouble() / MB)
        }

    companion object {
        private const val KEY_QUOTA_GB = "quota_gb"
        private const val KEY_START_DAY = "start_day"
        private const val MB = 1024L * 1024
        private const val GB = 1024L * 1024 * 1024
    }
}
