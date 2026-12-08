package com.zacky.docar.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zacky.docar.R
import com.zacky.docar.ui.theme.Latar
import com.zacky.docar.ui.theme.S4
import com.zacky.docar.ui.theme.Teks
import com.zacky.docar.ui.theme.TeksRedup
import kotlinx.coroutines.delay

/**
 * Overlay splash — tanpa library baru.
 * Tampilkan logo + label, lalu fade. Waktu render awal Compose jadi moment splash.
 */
@Composable
fun SplashOverlay(
    tampak: Boolean,
    onSelesai: () -> Unit,
) {
    if (!tampak) return

    var alphaTarget by remember { mutableStateOf(1f) }
    val alpha by animateFloatAsState(
        targetValue = alphaTarget,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "splash_alpha",
        finishedListener = { if (alphaTarget == 0f) onSelesai() },
    )

    LaunchedEffect(Unit) {
        // Tahan 600ms agar terlihat, lalu fade — total ~1 detik.
        delay(600)
        alphaTarget = 0f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Latar)
            .alpha(alpha),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.logo_mark),
                contentDescription = null,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(com.zacky.docar.ui.theme.PermukaanNaik)
                    .clip(RoundedCornerShape(18.dp)),
            )
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "DocScan AR",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = Teks,
                )
                Text(
                    text = "semua lokal · tidak ada server",
                    style = MaterialTheme.typography.labelSmall,
                    color = TeksRedup,
                )
            }
        }
    }
}
