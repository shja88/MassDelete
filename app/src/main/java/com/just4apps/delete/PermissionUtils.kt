package com.just4apps.delete

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

private val fullAccessPermissions: List<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO
    )
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    else -> listOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE
    )
}

fun mediaPermissions(): Array<String> {
    val permissions = fullAccessPermissions.toMutableList()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        // lets the user allow only some of the files
        permissions += Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    }
    return permissions.toTypedArray()
}

fun Context.hasFullMediaAccess(): Boolean = fullAccessPermissions.all { isPermissionGranted(it) }

fun Context.hasMediaAccess(): Boolean = hasFullMediaAccess() ||
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
    isPermissionGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

private fun Context.isPermissionGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
