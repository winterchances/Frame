package com.frame.cinema

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Small, privacy-conscious diagnostic journal.
 *
 * Business code supplies only already-known state; this class never queries the
 * repository or performs file I/O on the caller thread during normal logging.
 */
internal object FrameDiagnosticLogger {
    private const val PREFS = "frame_diagnostics"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_DETAILED = "detailed"
    private const val KEY_DETAILED_UNTIL = "detailed_until"
    private const val DETAILED_DURATION_MS = 60L * 60L * 1000L
    private const val MAX_FILE_BYTES = 2L * 1024L * 1024L
    private const val MAX_CRASH_FILE_BYTES = 1024L * 1024L
    private const val MAX_ROTATED_FILES = 4
    private const val TAG = "FrameDiag"

    @Volatile private var appContext: Context? = null
    @Volatile private var enabled = true
    @Volatile private var detailed = false
    @Volatile private var detailedExpiresAt = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var handlerInstalled = false
    private val fileLock = Any()
    private val writer = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(256),
        { runnable -> Thread(runnable, "FrameDiagnostics").apply { isDaemon = true } },
        ThreadPoolExecutor.DiscardOldestPolicy()
    )

    fun initialize(context: Context) {
        val app = context.applicationContext
        appContext = app
        val preferences = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = preferences.getBoolean(KEY_ENABLED, true)
        detailedExpiresAt = preferences.getLong(KEY_DETAILED_UNTIL, 0L)
        detailed = preferences.getBoolean(KEY_DETAILED, false) &&
            System.currentTimeMillis() < detailedExpiresAt
        if (!detailed) {
            preferences.edit().putBoolean(KEY_DETAILED, false).putLong(KEY_DETAILED_UNTIL, 0L).apply()
        }
        synchronized(this) {
            if (handlerInstalled) return
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                writeCrashSynchronously(thread, error)
                if (previous != null) {
                    previous.uncaughtException(thread, error)
                } else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    kotlin.system.exitProcess(10)
                }
            }
            handlerInstalled = true
        }
        event("app", "diagnostics_initialized", mapOf("detailed" to detailed.toString()))
    }

    fun isEnabled(): Boolean = enabled
    fun isDetailedEnabled(): Boolean {
        if (detailed && System.currentTimeMillis() >= detailedExpiresAt) {
            setDetailedEnabledInternal(false)
        }
        return enabled && detailed
    }

    fun setEnabled(context: Context, value: Boolean) {
        enabled = value
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, value).apply()
        if (!value) setDetailedEnabledInternal(false)
    }

    fun setDetailedEnabled(context: Context, value: Boolean) {
        detailed = value && enabled
        detailedExpiresAt = if (detailed) System.currentTimeMillis() + DETAILED_DURATION_MS else 0L
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DETAILED, detailed)
            .putLong(KEY_DETAILED_UNTIL, detailedExpiresAt)
            .apply()
        if (detailed) {
            mainHandler.postDelayed({
                if (System.currentTimeMillis() >= detailedExpiresAt) setDetailedEnabledInternal(false)
            }, DETAILED_DURATION_MS)
        }
        event("diagnostics", "detailed_mode_changed", mapOf("enabled" to detailed.toString()))
    }

    fun event(
        area: String,
        name: String,
        fields: Map<String, String> = emptyMap(),
        detailedOnly: Boolean = false
    ) {
        if (!enabled || (detailedOnly && !isDetailedEnabled())) return
        val context = appContext ?: return
        val record = JSONObject().apply {
            put("time", System.currentTimeMillis())
            put("area", safe(area))
            put("event", safe(name))
            put("thread", Thread.currentThread().name)
            fields.forEach { (key, value) -> put(safe(key), safe(value)) }
        }.toString()
        Log.d(TAG, record)
        writer.execute { appendLine(context, record) }
    }

    fun exportTo(context: Context, destination: Uri) {
        writer.submit(Runnable {}).get(5, TimeUnit.SECONDS)
        val directory = logDirectory(context.applicationContext)
        synchronized(fileLock) {
            val files = directory.listFiles()
                ?.filter { it.isFile && (it.name.endsWith(".jsonl") || it.name.startsWith("crash")) }
                ?.sortedBy { it.name }
                .orEmpty()
            val output = context.contentResolver.openOutputStream(destination)
                ?: throw IllegalStateException("无法打开导出目标")
            ZipOutputStream(output.buffered()).use { zip ->
                files.forEach { file ->
                    zip.putNextEntry(ZipEntry(file.name))
                    file.inputStream().buffered().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    private fun setDetailedEnabledInternal(value: Boolean) {
        detailed = value && enabled
        detailedExpiresAt = 0L
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean(KEY_DETAILED, detailed)
            ?.putLong(KEY_DETAILED_UNTIL, 0L)
            ?.apply()
    }

    private fun appendLine(context: Context, line: String) {
        synchronized(fileLock) {
            runCatching {
                val directory = logDirectory(context)
                val current = File(directory, "diagnostics.jsonl")
                if (current.exists() && current.length() + line.length + 1 > MAX_FILE_BYTES) rotate(directory)
                current.appendText(line + "\n", Charsets.UTF_8)
            }.onFailure { Log.w(TAG, "Unable to persist diagnostic event", it) }
        }
    }

    private fun rotate(directory: File) {
        File(directory, "diagnostics.$MAX_ROTATED_FILES.jsonl").delete()
        for (index in MAX_ROTATED_FILES - 1 downTo 1) {
            File(directory, "diagnostics.$index.jsonl").let { source ->
                if (source.exists()) source.renameTo(File(directory, "diagnostics.${index + 1}.jsonl"))
            }
        }
        File(directory, "diagnostics.jsonl").let { current ->
            if (current.exists()) current.renameTo(File(directory, "diagnostics.1.jsonl"))
        }
    }

    private fun writeCrashSynchronously(thread: Thread, error: Throwable) {
        val context = appContext ?: return
        runCatching {
            synchronized(fileLock) {
                val directory = logDirectory(context)
                val crashFile = File(directory, "crash.log")
                if (crashFile.exists() && crashFile.length() > MAX_CRASH_FILE_BYTES) {
                    File(directory, "crash.previous.log").delete()
                    crashFile.renameTo(File(directory, "crash.previous.log"))
                }
                crashFile.appendText(
                    buildString {
                        append("time=").append(System.currentTimeMillis()).append('\n')
                        append("thread=").append(thread.name).append('\n')
                        append(
                            Log.getStackTraceString(error)
                                .replace(Regex("content://\\S+"), "<content-uri>")
                                .replace(Regex("/storage/[^\\s:]+"), "<storage-path>")
                                .replace(Regex("/data/user/[^\\s:]+"), "<app-private-path>")
                        ).append('\n')
                    },
                    Charsets.UTF_8
                )
            }
        }.onFailure { Log.e(TAG, "Unable to persist crash details", it) }
    }

    private fun logDirectory(context: Context): File =
        File(context.filesDir, "diagnostics").apply { mkdirs() }

    private fun safe(value: String): String =
        value.replace('\n', ' ').replace('\r', ' ').take(512)
}
