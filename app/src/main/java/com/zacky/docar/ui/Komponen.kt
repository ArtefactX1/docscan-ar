package com.zacky.docar.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zacky.docar.ui.theme.Aksen
import com.zacky.docar.ui.theme.Latar
import com.zacky.docar.ui.theme.Permukaan
import com.zacky.docar.ui.theme.R2
import com.zacky.docar.ui.theme.S3
import com.zacky.docar.ui.theme.Teks
import com.zacky.docar.ui.theme.TeksRedup

/** Tombol ikon 48dp tanpa kotak; hanya lingkaran penanda saat aktif. */
@Composable
fun IkonKotak(
    ikon: Ikon,
    label: String,
    aktif: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (aktif) Aksen else Color.Transparent)
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        IkonGambar(
            ikon = ikon,
            warna = if (aktif) Latar else Teks.copy(alpha = 0.9f),
            ukuran = 20.dp,
        )
    }
}

/** Aksi sekunder: teks saja, tanpa kotak. */
@Composable
fun TeksAksi(teks: String, aktifkan: Boolean = true, onClick: () -> Unit) {
    Text(
        text = teks,
        style = MaterialTheme.typography.labelMedium,
        color = if (aktifkan) Aksen else TeksRedup,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(enabled = aktifkan, onClickLabel = teks, onClick = onClick)
            .semantics { role = Role.Button }
            .padding(vertical = S3),
    )
}

/** Satu aksi utama per layar. Warna + skala dianimasikan supaya responsif. */
@Composable
fun TombolPrimer(
    teks: String,
    aktif: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaksi = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val tertekan by interaksi.collectIsPressedAsState()
    val warnaLatar by androidx.compose.animation.animateColorAsState(
        targetValue = if (aktif) Aksen else Permukaan,
        animationSpec = tween(150),
        label = "primer_latar",
    )
    val skala by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (tertekan && aktif) 0.97f else 1f,
        animationSpec = tween(120),
        label = "primer_skala",
    )
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .graphicsLayer {
                scaleX = skala
                scaleY = skala
            }
            .clip(RoundedCornerShape(R2))
            .background(warnaLatar)
            .clickable(
                interactionSource = interaksi,
                indication = null,
                enabled = aktif,
                onClick = onClick,
            )
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = teks,
            style = MaterialTheme.typography.titleMedium,
            color = if (aktif) Latar else TeksRedup,
        )
    }
}

/** Pilihan tunggal dalam satu baris: yang aktif terisi, sisanya permukaan. */
@Composable
fun PilihanSegmen(
    teks: String,
    aktif: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tinggi: Dp = 48.dp,
) {
    Box(
        modifier = modifier
            .heightIn(min = tinggi)
            .clip(RoundedCornerShape(R2))
            .background(if (aktif) Aksen else Permukaan)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; selected = aktif },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = teks,
            style = MaterialTheme.typography.labelMedium,
            color = if (aktif) Latar else Teks,
        )
    }
}

/** Decode thumbnail dengan inSampleSize agar tidak memuat gambar penuh di main thread. */
fun muatThumb(path: String?, target: Int = 240): ImageBitmap? {
    if (path.isNullOrBlank()) return null
    return runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        var s = 1
        while (o.outWidth / s > target || o.outHeight / s > target) s *= 2
        val bmp = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = s },
        ) ?: return null
        bmp.asImageBitmap()
    }.getOrNull()
}

/** Baris pengaturan: label di kiri, nilai di kanan. */
@Composable
fun BarisPengaturan(
    label: String,
    nilai: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Teks)
        Text(nilai, style = MaterialTheme.typography.bodyMedium, color = TeksRedup)
    }
}
