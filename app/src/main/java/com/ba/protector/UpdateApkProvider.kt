package com.ba.protector

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Grants the Android installer read access to the selected, verified APK in the app cache. */
class UpdateApkProvider : ContentProvider() {
    override fun onCreate() = true

    override fun getType(uri: Uri): String? = if (uri.pathSegments.singleOrNull()?.let(apkName::matches) == true)
        APK_MIME else null

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Update APK is read-only")
        return ParcelFileDescriptor.open(apkFile(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?,
    ): Cursor {
        val apk = apkFile(uri)
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns).apply {
            addRow(columns.map { column ->
                when (column) {
                    OpenableColumns.DISPLAY_NAME -> apk.name
                    OpenableColumns.SIZE -> apk.length()
                    else -> null
                }
            })
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    private fun apkFile(uri: Uri): File {
        val name = uri.pathSegments.singleOrNull()?.takeIf(apkName::matches)
            ?: throw FileNotFoundException("Invalid update URI")
        val cache = context?.cacheDir ?: throw FileNotFoundException("Update cache unavailable")
        return File(File(cache, DIRECTORY), name).takeIf { it.isFile }
            ?: throw FileNotFoundException("Update APK unavailable")
    }

    companion object {
        internal const val DIRECTORY = "verified-updates"
        internal const val APK_MIME = "application/vnd.android.package-archive"
        private val apkName = Regex("""boad-[1-9][0-9]{0,9}\.apk""")
    }
}
