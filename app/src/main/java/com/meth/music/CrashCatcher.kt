package com.meth.music

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import java.io.File

/**
 * METH: the crash catcher. When the app crashes, the error is saved to a file before Android
 * closes the app. On the next start a plain dialog shows it, with Copy and Share, so a
 * listener can send it to us. Nothing leaves the phone unless the listener sends it.
 */
object CrashCatcher {
    private const val FILE = "last_crash.txt"
    private const val MAX_CHARS = 12_000

    /** Called first thing in [BitChordApplication.onCreate]. Keeps Android's own handler after ours. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val info = app.packageManager.getPackageInfo(app.packageName, 0)
                val text = buildString {
                    append("METH ").append(info.versionName).append(" · Android ").append(Build.VERSION.RELEASE)
                    append(" · ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
                    append("Thread: ").append(thread.name).append("\n\n")
                    append(error.stackTraceToString())
                }
                File(app.filesDir, FILE).writeText(text.take(MAX_CHARS))
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Called from [MainActivity.onCreate]: shows the last crash once, then forgets it. */
    fun showIfAny(activity: Activity) {
        val file = File(activity.filesDir, FILE)
        val text = runCatching { if (file.exists()) file.readText() else null }.getOrNull() ?: return
        file.delete()
        AlertDialog.Builder(activity)
            .setTitle(R.string.meth_crash_title)
            .setMessage(activity.getString(R.string.meth_crash_message) + "\n\n" + text.take(1_500))
            .setPositiveButton(R.string.meth_crash_copy) { _, _ ->
                val clipboard = activity.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("METH crash", text))
                Toast.makeText(activity, R.string.meth_crash_copied, Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton(R.string.meth_crash_share) { _, _ ->
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                runCatching { activity.startActivity(Intent.createChooser(send, null)) }
            }
            .setNegativeButton(R.string.meth_crash_close, null)
            .show()
    }
}
