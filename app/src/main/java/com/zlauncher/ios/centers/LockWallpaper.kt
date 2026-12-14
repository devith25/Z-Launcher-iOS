package com.zlauncher.ios.centers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/** The photo chosen for the iOS-style Lock Screen (stored privately in the app). */
object LockWallpaper {
    private fun file(ctx: Context) = File(ctx.filesDir, "lock_wallpaper.jpg")

    /** Original default gradient used until the user picks a photo. */
    val DefaultBrush = Brush.verticalGradient(
        listOf(Color(0xFF0B1A4A), Color(0xFF3A1F6E), Color(0xFF9A3A6A), Color(0xFFE2825A)),
    )

    fun save(ctx: Context, uri: Uri): Boolean = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxH = ctx.resources.displayMetrics.heightPixels
        var sample = 1
        while (bounds.outHeight / (sample * 2) >= maxH) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false
        file(ctx).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        true
    }.getOrDefault(false)

    fun load(ctx: Context): ImageBitmap? = runCatching {
        val f = file(ctx)
        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
    }.getOrNull()
}
