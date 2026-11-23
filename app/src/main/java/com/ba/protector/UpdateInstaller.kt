package com.ba.protector

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import java.io.IOException

internal class UpdateInstaller(private val context: Context) {
    @Suppress("DEPRECATION")
    private val signatureFlag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private val installed = context.packageManager.getPackageInfo(context.packageName, signatureFlag)
    @Suppress("DEPRECATION")
    val installedVersionCode: Int get() = installed.versionCode
    val installedVersionName: String get() = installed.versionName ?: installedVersionCode.toString()

    fun canInstall() = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun permissionSettings() = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null)
    )

    fun prepare(release: UpdateRelease, source: GithubUpdateSource): File {
        val directory = File(context.cacheDir, UpdateApkProvider.DIRECTORY)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create update cache")
        val part = File.createTempFile("download-", ".apk", directory)
        try {
            source.download(release, part)
            verifyPackage(part, release)
            val target = File(directory, release.assetName)
            if (!part.renameTo(target)) throw IOException("Cannot save verified APK")
            return target
        } finally {
            part.delete()
        }
    }

    fun showConfirmation(activity: Activity, apk: File) {
        val uri = Uri.Builder().scheme("content")
            .authority(context.packageName + ".updates").appendPath(apk.name).build()
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, UpdateApkProvider.APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData = ClipData.newRawUri("B.O.A.D.", uri)
        activity.startActivity(intent)
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(apk: File, release: UpdateRelease) {
        val archive = context.packageManager.getPackageArchiveInfo(apk.absolutePath, signatureFlag)
            ?: throw InvalidUpdateException()
        val installedSignatures = signatures(installed)
        val archiveVersion = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
        if (archive.packageName != installed.packageName ||
            archiveVersion != release.versionCode.toLong() || archive.versionName != release.versionName ||
            !release.isNewerThan(installedVersionCode) ||
            installedSignatures.isEmpty() || signatures(archive) != installedSignatures
        ) throw InvalidUpdateException()
    }

    @Suppress("DEPRECATION")
    private fun signatures(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28) {
        info.signingInfo?.apkContentsSigners?.toSet().orEmpty()
    } else info.signatures?.toSet().orEmpty()
}

internal class InvalidUpdateException : IOException("Update package, version or signing certificate does not match")
