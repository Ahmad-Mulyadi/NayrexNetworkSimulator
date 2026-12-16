package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File

data class CrashReport(
    val breadcrumbs: String,
    val uptimeSec: Long,
    val reason: String,
    val freeRamMb: Long,
    val totalRamMb: Long,
    val deviceInfo: String
)

object CrashGuard {
    private const val CRASH_FILE = "nayrex_last_crash.txt"
    private val breadcrumbs = ArrayDeque<String>(12)
    private val lock = Any()
    private val startMs = System.currentTimeMillis()
    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrashReport(appCtx, throwable)
            } catch (_: Throwable) {
            }
            prevHandler?.uncaughtException(thread, throwable)
        }
    }

    fun recordBreadcrumb(step: String) {
        synchronized(lock) {
            if (breadcrumbs.size >= 8) breadcrumbs.removeFirst()
            breadcrumbs.addLast(step.take(40))
        }
    }

    private fun writeCrashReport(context: Context, throwable: Throwable) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mem = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mem)
        val freeMb = (mem.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val totalMb = (mem.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val uptimeSec = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
        val trail = synchronized(lock) {
            if (breadcrumbs.isEmpty()) "awal" else breadcrumbs.joinToString(" -> ")
        }
        val reason = "${throwable.javaClass.simpleName}: ${throwable.message?.take(90) ?: "unknown"}"
        val dev = "${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})"
        val payload = listOf(trail, uptimeSec.toString(), reason, freeMb.toString(), totalMb.toString(), dev)
            .joinToString("\n")
        File(context.filesDir, CRASH_FILE).writeText(payload)
    }

    fun consumePendingReport(context: Context): CrashReport? {
        return try {
            val f = File(context.applicationContext.filesDir, CRASH_FILE)
            if (!f.exists()) return null
            val lines = f.readLines()
            f.delete()
            if (lines.size < 6) return null
            CrashReport(
                breadcrumbs = lines[0],
                uptimeSec = lines[1].toLongOrNull() ?: 0L,
                reason = lines[2],
                freeRamMb = lines[3].toLongOrNull() ?: 0L,
                totalRamMb = lines[4].toLongOrNull() ?: 0L,
                deviceInfo = lines[5]
            )
        } catch (_: Throwable) {
            null
        }
    }
}
