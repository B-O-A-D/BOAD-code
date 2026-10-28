package com.ba.protector

import android.content.Context
import android.os.Build
import android.provider.Settings
import java.io.File
import java.util.UUID

internal object BootMarker {
    // If no stable boot identifier is readable, a fresh process must wait again.
    private val processMarker = "process:${UUID.randomUUID()}"

    fun current(context: Context): String {
        if (Build.VERSION.SDK_INT >= 24) {
            val count = runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)
            }.getOrNull()
            if (count != null) return "boot:$count"
        }
        val bootId = runCatching { File("/proc/sys/kernel/random/boot_id").readText().trim() }.getOrNull()
        return if (!bootId.isNullOrEmpty()) "id:$bootId" else processMarker
    }
}
