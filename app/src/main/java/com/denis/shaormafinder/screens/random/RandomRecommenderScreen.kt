package com.denis.shaormafinder.screens.random

import com.denis.shaormafinder.screens.common.RemoteStoreImage
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.denis.shaormafinder.R
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.domain.WheelCandidates
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import com.denis.shaormafinder.viewModel.DashboardViewModel

/** Câte poze din roată descărcăm dinainte, la deschiderea ecranului. */
private const val WHEEL_PRELOAD_IMAGES = 15

@Composable
fun RandomRecommenderScreen(
    allStores: List<StoreModel>,
    onBackClick: () -> Unit,
    viewModel: DashboardViewModel,
    onStoreClick: (StoreModel) -> Unit
) {
    var isSpinning by remember { mutableStateOf(false) }
    // Doar localuri deschise și apropiate (vezi WheelCandidates).
    val useDistance = viewModel.wheelUsesDistance
    val candidates = remember(allStores, viewModel.lastCalculationTimestamp, useDistance) {
        WheelCandidates.pick(allStores.toList(), useDistance = useDistance)
    }
    var currentDisplayStore by remember { mutableStateOf<StoreModel?>(null) }
    var finalStore by remember { mutableStateOf<StoreModel?>(null) }

    // Preîncărcăm cel mult câteva poze, alese la întâmplare, cât timp utilizatorul citește ecranul.
    // Nu toate: fără locație sau la alt oraș, candidații pot fi sute (tot orașul sau toată țara).
    // Restul se încarcă în timpul învârtirii, cu iconița de rezervă dacă întârzie.
    val preloadContext = LocalContext.current
    LaunchedEffect(candidates) {
        candidates.shuffled().take(WHEEL_PRELOAD_IMAGES).forEach { store ->
            preloadContext.imageLoader.enqueue(
                ImageRequest.Builder(preloadContext).data(store.ImagePath).build()
            )
        }
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val infiniteTransition = rememberInfiniteTransition(label = "spin_rotation")
    val spinButtonRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing)
        ),
        label = "button_rotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.black2))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp, start = 16.dp, end = 16.dp, bottom = 24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(45.dp)
                        .background(
                            color = colorResource(R.color.black3).copy(alpha = 0.8f),
                            shape = CircleShape
                        )
                        .clickable { onBackClick() }
                        .align(Alignment.CenterStart),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.back),
                        contentDescription = "Înapoi",
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = "Roata indecisului",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.gold),
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .padding(horizontal = 32.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = colorResource(R.color.black3)
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        currentDisplayStore == null && finalStore == null -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Casino,
                                    contentDescription = null,
                                    tint = colorResource(R.color.gold),
                                    modifier = Modifier.size(80.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Apasă START pentru\no recomandare rapidă",
                                    fontSize = 18.sp,
                                    color = Color.Gray,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        else -> {
                            StoreDisplayCard(
                                store = if (isSpinning) currentDisplayStore!! else finalStore!!,
                                isSpinning = isSpinning,
                                onClick = { if (!isSpinning) onStoreClick(finalStore!!) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = {
                    if (!isSpinning && candidates.isNotEmpty()) {
                        viewModel.onWheelSpun()
                        isSpinning = true
                        finalStore = null

                        scope.launch {
                            val iterations = 12
                            val baseDelay = 200L
                            val winner = candidates.random()

                            repeat(iterations) { iteration ->
                                val isLast = iteration == iterations - 1
                                val nextStore = if (isLast) winner else candidates.random()
                                val request = ImageRequest.Builder(context)
                                    .data(nextStore.ImagePath)
                                    .build()

                                // Așteptăm imaginea înainte s-o afișăm (altfel apare gri), dar cu limită de timp,
                                // ca roata să nu înghețe pe internet slab. Câștigătorul primește mai mult timp.
                                withTimeoutOrNull(if (isLast) 4_000L else 700L) {
                                    context.imageLoader.execute(request)
                                }
                                currentDisplayStore = nextStore

                                val progressFactor = iteration.toFloat() / iterations
                                val currentDelay = (baseDelay * (1 + progressFactor * 2)).toLong()
                                delay(currentDelay)
                            }

                            finalStore = winner
                            isSpinning = false
                        }
                    }
                },
                enabled = !isSpinning && candidates.isNotEmpty(),
                modifier = Modifier
                    .size(120.dp)
                    .rotate(if (isSpinning) spinButtonRotation else 0f),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorResource(R.color.gold),
                    disabledContainerColor = Color.Gray
                )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = "Rotește",
                        tint = Color.Black,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isSpinning) "..." else "START",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = when {
                    candidates.isEmpty() -> "Nu există restaurante disponibile"
                    isSpinning -> "Se caută..."
                    finalStore != null -> "Apasă pe card pentru detalii"
                    else -> if (useDistance && viewModel.currentUserLocation != null) "Alegem dintre ${candidates.size} localuri deschise din apropiere"
                    else "Alegem dintre ${candidates.size} localuri deschise"
                },
                fontSize = 14.sp,
                color = if (isSpinning) colorResource(R.color.gold) else Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StoreDisplayCard(
    store: StoreModel,
    isSpinning: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = !isSpinning) { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RemoteStoreImage(
            url = store.ImagePath,
            contentDescription = store.Title,
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(16.dp))
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = store.Title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        if (store.distanceToUser >= 0) {
            Text(
                text = com.denis.shaormafinder.screens.common.formatDistance(store.distanceToUser),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorResource(R.color.gold),
                textAlign = TextAlign.Center
            )
        }

        com.denis.shaormafinder.screens.common.PriceLine(
            store = store,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.location),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = store.Address,
                fontSize = 14.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = store.Activity,
            fontSize = 14.sp,
            color = Color.White.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )

        if (!isSpinning) {
            Spacer(modifier = Modifier.height(12.dp))
            Icon(
                imageVector = Icons.Default.Casino,
                contentDescription = "Câştigător",
                tint = colorResource(R.color.gold),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}