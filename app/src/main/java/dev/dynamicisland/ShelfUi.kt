package dev.dynamicisland

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShelfBody(host: IslandHost) {
    val items = IslandState.shelf
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        if (items.isEmpty()) {
            Hint("Поделитесь файлами в Dynamic Island из любого приложения")
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().height(84.dp),
            ) {
                items(items, key = { it.id }) { item -> ShelfTile(item, host) }
            }
        }
    }
}

@Composable
private fun ShelfTile(item: ShelfItem, host: IslandHost) {
    val thumbnail = rememberThumbnail(item)
    Column(Modifier.width(64.dp)) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1F1F1F))
                .clickable { host.openShelfItem(item) },
        ) {
            if (thumbnail != null) {
                Image(thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { FileGlyph() }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color.Black)
                    .clickable { host.removeShelfItem(item) },
                contentAlignment = Alignment.Center,
            ) {
                Text("×", color = Color.White, fontSize = 10.sp)
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color.Black)
                    .clickable { host.shareShelfItem(item) },
                contentAlignment = Alignment.Center,
            ) {
                ShareGlyph()
            }
        }
        Text(item.name, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun rememberThumbnail(item: ShelfItem): ImageBitmap? {
    var image by remember(item.path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.path) {
        image = withContext(Dispatchers.IO) {
            if (!item.mime.startsWith("image/")) return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(item.path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 128 || bounds.outHeight / sample > 128) sample *= 2
            BitmapFactory.decodeFile(item.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.asImageBitmap()
        }
    }
    return image
}

@Composable
private fun FileGlyph() {
    Canvas(Modifier.size(22.dp)) {
        val stroke = Stroke(width = size.width * 0.08f, cap = StrokeCap.Round)
        val fold = size.width * 0.3f
        drawPath(
            Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width - fold, 0f)
                lineTo(size.width, fold)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            },
            Color(0xFF9AA0A6),
            style = stroke,
        )
        drawLine(Color(0xFF9AA0A6), Offset(size.width - fold, 0f), Offset(size.width - fold, fold), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(Color(0xFF9AA0A6), Offset(size.width - fold, fold), Offset(size.width, fold), strokeWidth = stroke.width, cap = StrokeCap.Round)
    }
}

@Composable
private fun ShareGlyph() {
    Canvas(Modifier.size(8.dp)) {
        val stroke = size.width * 0.15f
        drawLine(Color.White, Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.4f, 0f), Offset(size.width, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(size.width, 0f), Offset(size.width, size.height * 0.6f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}
