package com.example.wifiusage

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process

/** Reads Wi-Fi usage for this phone from the system. */
class UsageHelper(private val context: Context) {

    private val statsManager =
        context.getSystemService(NetworkStatsManager::class.java)

    /** True when the user has turned on "usage access" for this app. */
    @Suppress("DEPRECATION")
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Wi-Fi bytes (download plus upload) between two times, all apps together. */
    fun totalBytes(fromMillis: Long, toMillis: Long): Long {
        val bucket = statsManager.querySummaryForDevice(
            ConnectivityManager.TYPE_WIFI, null, fromMillis, toMillis
        ) ?: return 0L
        return bucket.rxBytes + bucket.txBytes
    }

    /** Top apps by Wi-Fi bytes between two times, biggest first. */
    fun topApps(fromMillis: Long, toMillis: Long, count: Int): List<Pair<String, Long>> {
        val bytesByUid = HashMap<Int, Long>()
        val stats: NetworkStats = statsManager.queryDetails(
            ConnectivityManager.TYPE_WIFI, null, fromMillis, toMillis
        )
        val bucket = NetworkStats.Bucket()
        while (stats.hasNextBucket()) {
            stats.getNextBucket(bucket)
            val used = bucket.rxBytes + bucket.txBytes
            bytesByUid[bucket.uid] = (bytesByUid[bucket.uid] ?: 0L) + used
        }
        stats.close()

        return bytesByUid.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .take(count)
            .map { appName(it.key) to it.value }
    }

    private fun appName(uid: Int): String {
        val pm = context.packageManager
        val packageName = pm.getPackagesForUid(uid)?.firstOrNull()
            ?: return context.getString(R.string.unknown_app)
        return try {
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
