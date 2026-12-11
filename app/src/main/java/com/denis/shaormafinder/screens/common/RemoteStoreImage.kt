package com.denis.shaormafinder.screens.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.denis.shaormafinder.R
import com.denis.shaormafinder.utils.NetworkReconnects
import kotlinx.coroutines.delay

/** De câte ori reîncercăm o poză care n-a venit (rețea slabă, server lent). */
private const val MAX_RETRIES = 2

/**
 * Poza unui local. Cât se încarcă sau dacă nu vine deloc, arată o iconiță în loc de un dreptunghi gri gol,
 * iar dacă încărcarea eșuează, mai încearcă de două ori singură.
 */
@Composable
fun RemoteStoreImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    // Când revine internetul, o poză care a eșuat primește din nou toate reîncercările.
    val reconnects by NetworkReconnects.count(context).collectAsState()
    var attempt by remember(url, reconnects) { mutableIntStateOf(0) }
    var showIcon by remember(url) { mutableStateOf(true) }
    var failedAttempt by remember(url, reconnects) { mutableIntStateOf(-1) }

    // După o eroare, așteaptă puțin și mai încearcă (de cel mult MAX_RETRIES ori).
    LaunchedEffect(url, failedAttempt) {
        if (failedAttempt >= 0 && failedAttempt == attempt && attempt < MAX_RETRIES) {
            delay(1500L * (attempt + 1))
            attempt++
        }
    }

    Box(
        modifier = modifier.background(Color(0xFF3A3A3A)),
        contentAlignment = Alignment.Center
    ) {
        if (showIcon) {
            Icon(
                imageVector = Icons.Filled.Restaurant,
                contentDescription = null,
                tint = colorResource(R.color.gold).copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(0.35f).aspectRatio(1f)
            )
        }
        if (url.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(url)
                    // Parametrul schimbă cererea la fiecare reîncercare, ca imaginea să fie cerută din nou.
                    .setParameter("retry", "$reconnects-$attempt", memoryCacheKey = null)
                    .crossfade(true)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                onState = { state ->
                    when (state) {
                        is AsyncImagePainter.State.Success -> showIcon = false
                        is AsyncImagePainter.State.Error -> {
                            showIcon = true
                            failedAttempt = attempt
                        }
                        else -> Unit
                    }
                }
            )
        }
    }
}
