package directory.storyboard.pulse.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import directory.storyboard.pulse.data.LogoCache
import directory.storyboard.pulse.data.RenewalMath
import directory.storyboard.pulse.data.Subscription
import directory.storyboard.pulse.ui.theme.PulseLight

@Composable
fun SubBrandBadge(
    sub: Subscription,
    size: Dp = 36.dp,
    circular: Boolean = false
) {
    val context = LocalContext.current
    var bitmap by remember(sub.domain) { mutableStateOf<Bitmap?>(LogoCache.getCachedSync(context, sub.domain)) }

    LaunchedEffect(sub.domain) {
        if (bitmap == null && sub.domain.isNotBlank()) {
            bitmap = LogoCache.load(context, sub.domain)
        }
    }

    val shape = if (circular) CircleShape else RoundedCornerShape(size * 0.28f)
    val accent = Color(sub.category.accentHex)

    if (bitmap != null) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(Color.White)
                .border(0.75.dp, PulseLight.Divider, shape)
                .padding(if (size >= 24.dp) 3.dp else 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = sub.service,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (size < 20.dp) sub.service.take(1).uppercase() else RenewalMath.initials(sub.service),
                color = Color.White,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
