package com.sonora.data

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Crash reports that never leave the phone on their own. SONORA has no
 * network access, so instead of a crash service an uncaught exception is
 * written to a small file in app storage (the last [KEEP] are kept), and
 * Settings offers to share them through the system share sheet, where the
 * user decides where they go.
 */
object CrashLog {

    const val KEEP = 10
    private const val DIR = "crashes"

    /** Chains in front of the existing handler, so Android still shows its crash dialog. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread.name, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun reports(context: Context): List<File> =
        dir(context).listFiles { f -> f.name.endsWith(".txt") }?.sortedByDescending { it.name } ?: emptyList()

    fun clear(context: Context) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    /** Every saved report, newest first, for the share sheet. */
    fun shareText(context: Context): String =
        reports(context).joinToString("\n\n") { it.readText() }.take(200_000)

    private fun write(context: Context, thread: String, error: Throwable) {
        val now = LocalDateTime.now()
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).let { "${it.versionName} (${it.longVersionCodeCompat()})" }
        }.getOrNull() ?: "?"
        val text = format(
            time = now.withNano(0).toString(),
            app = version,
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            thread = thread,
            error = error,
        )
        val dir = dir(context).apply { mkdirs() }
        File(dir, "crash-${now.format(STAMP)}.txt").writeText(text)
        reports(context).drop(KEEP).forEach { it.delete() }
    }

    /** One report: who, where, when, then the full stack trace. Pure. */
    fun format(time: String, app: String, device: String, android: String, thread: String, error: Throwable): String {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString().trimEnd()
        return buildString {
            appendLine("Spindle crash report")
            appendLine("Time:    $time")
            appendLine("App:     $app")
            appendLine("Device:  $device")
            appendLine("Android: $android")
            appendLine("Thread:  $thread")
            appendLine()
            append(trace)
        }
    }

    private fun dir(context: Context) = File(context.filesDir, DIR)

    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    @Suppress("DEPRECATION")
    private fun android.content.pm.PackageInfo.longVersionCodeCompat(): Long =
        if (Build.VERSION.SDK_INT >= 28) longVersionCode else versionCode.toLong()
}
