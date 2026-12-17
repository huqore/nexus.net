package net.nexus.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The user's own photo behind the interface (blurred and darkened to taste). Picked from the gallery, scaled down and kept as JPEG in the app's private folder.
 */
enum class CustomPhoto(val file: String, val maxSide: Int) {
    BACKGROUND("bg.jpg", 1600),
}

object CustomPhotos {
    private fun file(ctx: Context, kind: CustomPhoto) = File(File(ctx.filesDir, "custom").apply { mkdirs() }, kind.file)

    /** Copies the picked image in. Returns the new version stamp, or 0 when it could not be read. */
    suspend fun save(ctx: Context, uri: Uri, kind: CustomPhoto): Long = withContext(Dispatchers.IO) {
        runCatching {
            val src = decode(ctx, uri, kind.maxSide) ?: return@runCatching 0L
            file(ctx, kind).outputStream().use { src.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            System.currentTimeMillis()
        }.getOrDefault(0L)
    }

    fun delete(ctx: Context, kind: CustomPhoto) {
        runCatching { file(ctx, kind).delete() }
    }

    fun load(ctx: Context, kind: CustomPhoto): ImageBitmap? = runCatching {
        val f = file(ctx, kind)
        if (!f.exists()) null else BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
    }.getOrNull()

    private fun decode(ctx: Context, uri: Uri, maxSide: Int): Bitmap? =
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                val w = info.size.width; val h = info.size.height
                val k = maxSide.toFloat() / maxOf(w, h)
                if (k < 1f) d.setTargetSize((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }

}

/** Loads a custom photo off the main thread; [version] changes when a new one is saved. */
@Composable
fun rememberCustomPhoto(kind: CustomPhoto, version: Long): ImageBitmap? {
    val ctx = LocalContext.current
    var bmp by remember(kind) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(kind, version) {
        bmp = if (version <= 0L) null else withContext(Dispatchers.IO) { CustomPhotos.load(ctx, kind) }
    }
    return bmp
}

/**
 * The background photo, cropped to fill, blurred and darkened. The blur is worked out once on a
 * small copy (off the main thread) and drawn stretched as a still image: no per-frame blur, so it
 * costs nothing while the screen animates (live RenderEffect blur made weak phones stutter).
 */
@Composable
fun PhotoBackdrop(photo: ImageBitmap, blurDp: Int, dimPercent: Int, modifier: Modifier = Modifier) {
    var shown by remember(photo) { mutableStateOf(if (blurDp <= 0) photo else BlurCache.peek(photo, blurDp)) }
    LaunchedEffect(photo, blurDp) {
        shown = if (blurDp <= 0) photo else withContext(Dispatchers.Default) { BlurCache.get(photo, blurDp) }
    }
    Box(modifier.fillMaxSize()) {
        shown?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (dimPercent > 0) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimPercent / 100f)))
    }
}

/** Last few blurred copies, so the home screen and the settings preview share the work. */
private object BlurCache {
    private val map = LinkedHashMap<Pair<Int, Int>, ImageBitmap>()

    @Synchronized fun peek(photo: ImageBitmap, blur: Int): ImageBitmap? = map[System.identityHashCode(photo) to blur]

    fun get(photo: ImageBitmap, blur: Int): ImageBitmap {
        peek(photo, blur)?.let { return it }
        val out = blurred(photo, blur)
        synchronized(this) {
            map[System.identityHashCode(photo) to blur] = out
            while (map.size > 4) map.remove(map.keys.first())
        }
        return out
    }
}

/** Downscale (stronger blur = smaller copy) and three box-blur passes, which look like a gaussian. */
private fun blurred(photo: ImageBitmap, blur: Int): ImageBitmap {
    val src = photo.asAndroidBitmapCompat() ?: return photo
    val k = 360f / maxOf(src.width, src.height) / (1f + blur / 12f)
    val w = (src.width * k).toInt().coerceAtLeast(8)
    val h = (src.height * k).toInt().coerceAtLeast(8)
    val small = Bitmap.createScaledBitmap(src, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
    val px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
    val r = (blur / 6).coerceIn(1, 8)
    val tmp = IntArray(px.size)
    repeat(3) { boxBlur(px, tmp, w, h, r, horizontal = true); boxBlur(tmp, px, w, h, r, horizontal = false) }
    small.setPixels(px, 0, w, 0, 0, w, h)
    return small.asImageBitmap()
}

private fun boxBlur(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val len = if (horizontal) w else h
    val lines = if (horizontal) h else w
    val div = 2 * r + 1
    for (line in 0 until lines) {
        var ra = 0; var rr = 0; var rg = 0; var rb = 0
        fun at(i: Int): Int {
            val c = i.coerceIn(0, len - 1)
            return if (horizontal) src[line * w + c] else src[c * w + line]
        }
        for (i in -r..r) { val p = at(i); ra += p ushr 24; rr += (p shr 16) and 0xFF; rg += (p shr 8) and 0xFF; rb += p and 0xFF }
        for (i in 0 until len) {
            val idx = if (horizontal) line * w + i else i * w + line
            dst[idx] = ((ra / div) shl 24) or ((rr / div) shl 16) or ((rg / div) shl 8) or (rb / div)
            val out = at(i - r); val inp = at(i + r + 1)
            ra += (inp ushr 24) - (out ushr 24)
            rr += ((inp shr 16) and 0xFF) - ((out shr 16) and 0xFF)
            rg += ((inp shr 8) and 0xFF) - ((out shr 8) and 0xFF)
            rb += (inp and 0xFF) - (out and 0xFF)
        }
    }
}

private fun ImageBitmap.asAndroidBitmapCompat(): Bitmap? = runCatching { this.asAndroidBitmap() }.getOrNull()
