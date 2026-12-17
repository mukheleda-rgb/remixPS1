package com.mokhalad.ps1engineer

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class StationWallpaper(val id: String, val arabic: String, val english: String) {
    BLUE("blue", "أزرق عميق", "Deep Blue"),
    WAVES("waves", "أمواج", "Waves"),
    ARCS("arcs", "أقواس", "Arcs");

    val asset: String get() = "wallpapers/bundled_$id.jpg"
    fun label(ar: Boolean): String = if (ar) arabic else english

    companion object {
        const val PREF = "bundled_wallpaper"
        fun fromId(id: String?): StationWallpaper? = entries.firstOrNull { it.id == id }
    }
}

// Keep labels legible even on the bright parts of the supplied photos.
internal fun wallpaperScrim(dim: Float, dark: Boolean): Float =
    dim.coerceIn(if (dark) .56f else .80f, .90f)

@Composable
internal fun StationWallpaperImage(
    wallpaper: StationWallpaper,
    modifier: Modifier = Modifier,
    thumbnail: Boolean = false,
) {
    val assets = LocalContext.current.assets
    val bitmap by produceState<ImageBitmap?>(null, wallpaper, thumbnail, assets) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = if (thumbnail) 8 else 1 }
                assets.open(wallpaper.asset).use { BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap() }
            }.getOrNull()
        }
    }
    val image = bitmap
    if (image != null) Image(image, null, modifier, contentScale = ContentScale.Crop)
    else Spacer(modifier)
}

@Composable
internal fun StationWallpaperGallery(
    ar: Boolean,
    selected: StationWallpaper?,
    onSelect: (StationWallpaper?) -> Unit,
) {
    Text(if (ar) "خلفيات مدمجة" else "Built-in wallpapers", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StationWallpaper.entries.forEach { wallpaper ->
            Column(Modifier.weight(1f)) {
                StationWallpaperImage(
                    wallpaper, Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(8.dp)),
                    thumbnail = true,
                )
                FilterChip(
                    selected = selected == wallpaper,
                    onClick = { onSelect(wallpaper) },
                    label = { Text(wallpaper.label(ar)) },
                )
            }
        }
    }
    if (selected != null) {
        TextButton(onClick = { onSelect(null) }) {
            Text(if (ar) "العودة للخلفية السابقة" else "Use previous background")
        }
    }
}
