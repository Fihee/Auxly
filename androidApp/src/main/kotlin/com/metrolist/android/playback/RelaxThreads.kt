package com.metrolist.android.playback

import android.os.Process
import java.io.File
import java.io.IOException

/** Runs this app's threads named [name] as background work, which Android keeps on the low-power cores, or normally again. */
internal fun relaxThreads(
    name: String,
    relaxed: Boolean,
) {
    val priority = if (relaxed) Process.THREAD_PRIORITY_BACKGROUND else Process.THREAD_PRIORITY_DEFAULT
    File("/proc/self/task").listFiles().orEmpty().forEach { task ->
        try {
            if (File(task, "comm").readText().trim() == name) Process.setThreadPriority(task.name.toInt(), priority)
        } catch (_: IOException) {
            // The thread ended meanwhile.
        } catch (_: IllegalArgumentException) {
            // The same, one step later.
        }
    }
}
