package com.denis.shaormafinder.screens.map

import android.content.Intent
import android.location.Location
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.constraintlayout.compose.ConstraintLayout
import com.denis.shaormafinder.R
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.screens.results.ItemsNearest
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.launch

@Composable
fun MapScreen(
    store: StoreModel,
    currentUserLocation: Location?,
    isFavorite: Boolean = false,
    onFavoriteClick: () -> Unit = {},
    onBackClick: () -> Unit
) {
    if (store.Latitude == 0.0 || store.Longitude == 0.0) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colorResource(R.color.black2)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Locația nu este disponibilă pentru acest restaurant\n\nTe rugăm să contactezi localul direct",
                fontSize = 18.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp)
            )
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storeLatlng = LatLng(store.Latitude, store.Longitude)

    val userLatLng = remember(currentUserLocation) {
        currentUserLocation?.let { LatLng(it.latitude, it.longitude) }
    }

    val storeMarkerState = remember(store.firebaseKey) { MarkerState(position = storeLatlng) }

    val userMarkerState = remember { MarkerState() }
    LaunchedEffect(userLatLng) {
        userLatLng?.let { userMarkerState.position = it }
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(storeLatlng, 15f)
    }

    LaunchedEffect(store.firebaseKey) {
        cameraPositionState.position = CameraPosition.fromLatLngZoom(storeLatlng, 15f)
    }


    ConstraintLayout(modifier = Modifier.fillMaxSize()) {
        val (map, detail, backBtn, centerBtn) = createRefs()

        val mapProperties = remember {
            MapProperties(
                isMyLocationEnabled = false,
                mapType = MapType.NORMAL
            )
        }

        val uiSettings = remember {
            MapUiSettings(
                zoomControlsEnabled = false,
                myLocationButtonEnabled = false,
                mapToolbarEnabled = true,
                compassEnabled = true
            )
        }

        GoogleMap(
            modifier = Modifier.fillMaxSize().constrainAs(map) { centerTo(parent) },
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = uiSettings
        ) {
            Marker(
                state = storeMarkerState,
                title = store.Title,
                snippet = store.Address,
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
            )

            userLatLng?.let {
                Marker(
                    state = userMarkerState,
                    title = "Locația ta",
                    snippet = "Ești aici",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
                )
            }
        }

        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(top = 16.dp, start = 16.dp)
                .size(45.dp)
                .background(colorResource(R.color.black3).copy(alpha = 0.8f), CircleShape)
                .clickable { onBackClick() }
                .constrainAs(backBtn) {
                    top.linkTo(parent.top)
                    start.linkTo(parent.start)
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.back),
                contentDescription = "Înapoi",
                modifier = Modifier.size(24.dp)
            )
        }

        userLatLng?.let { location ->
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 16.dp, end = 16.dp)
                    .size(45.dp)
                    .background(colorResource(R.color.black3).copy(alpha = 0.8f), CircleShape)
                    .clickable {
                        scope.launch {
                            cameraPositionState.animate(
                                update = CameraUpdateFactory.newLatLngZoom(location, 15f),
                                durationMs = 1000
                            )
                        }
                    }
                    .constrainAs(centerBtn) {
                        top.linkTo(parent.top)
                        end.linkTo(parent.end)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = "Centrează pe mine",
                    tint = colorResource(R.color.gold),
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .wrapContentHeight()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .fillMaxWidth()
                .background(colorResource(R.color.black3), shape = RoundedCornerShape(10.dp))
                .padding(6.dp)
                .constrainAs(detail) {
                    centerHorizontallyTo(parent)
                    bottom.linkTo(parent.bottom)
                }
        ) {
            item {
                ItemsNearest(
                    item = store,
                    isFavorite = isFavorite,
                    onFavoriteClick = onFavoriteClick
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StoreActionButton(
                        label = "Navighează",
                        icon = Icons.Default.Directions,
                        primary = true,
                        modifier = Modifier.weight(1.4f)
                    ) {
                        com.denis.shaormafinder.utils.PlayEngagement.onNavigationStarted(context)
                        val uri = Uri.parse(
                            "https://www.google.com/maps/dir/?api=1&destination=${store.Latitude},${store.Longitude}"
                        )
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }
                    StoreActionButton(
                        label = "Sună",
                        icon = Icons.Default.Call,
                        enabled = store.hasValidPhoneNumber(),
                        modifier = Modifier.weight(1f)
                    ) {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${store.getCleanPhoneNumber()}"))
                        runCatching { context.startActivity(dialIntent) }
                    }
                    StoreActionButton(
                        label = "Trimite",
                        icon = Icons.Default.Share,
                        modifier = Modifier.weight(1f)
                    ) {
                        val text = "Hai la o shaorma la ${store.Title} (${store.Address})!\n" +
                                "https://www.google.com/maps/search/?api=1&query=${store.Latitude},${store.Longitude}\n\n" +
                                "Găsit cu Shaorma Finder: https://play.google.com/store/apps/details?id=${context.packageName}"
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "Trimite localul")) }
                    }
                }
            }
            // Livrare, preț, site: apar doar dacă localul are aceste date în Firebase.
            if (store.Delivery.isNotEmpty() || store.Website.isNotBlank()) {
                item {
                    StoreExtras(store = store, onOpenLink = { url ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    })
                }
            }
            // Doar pentru localurile reale (nu și pentru varianta temporară fără date).
            if (store.Address.isNotBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { com.denis.shaormafinder.utils.Feedback.reportStore(context, store) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "  Preț, program sau poză greșită? Raportează",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

/** Platformele de livrare: nume afișat + culorile lor, în ordinea în care apar. */
private data class DeliveryPlatform(val label: String, val background: Color, val text: Color)

private val deliveryPlatforms = linkedMapOf(
    "wolt" to DeliveryPlatform("Wolt", Color(0xFF009DE0), Color.White),
    "glovo" to DeliveryPlatform("Glovo", Color(0xFFFFC244), Color(0xFF1D1D1B)),
    "bolt" to DeliveryPlatform("Bolt Food", Color(0xFF34D186), Color(0xFF1D1D1B)),
    "tazz" to DeliveryPlatform("Tazz", Color(0xFFE9322E), Color.White)
)

/**
 * Rândul de sub butoane: "Livrare: [Wolt] [Glovo] [Bolt Food] [Site]".
 * Apare doar dacă localul are măcar una dintre aceste informații.
 */
@Composable
private fun StoreExtras(store: StoreModel, onOpenLink: (String) -> Unit) {
    val gold = colorResource(R.color.gold)
    val neutral = DeliveryPlatform("", colorResource(R.color.black2), gold)
    val chips = buildList {
        deliveryPlatforms.forEach { (key, platform) -> store.Delivery[key]?.let { add(platform to it) } }
        // Platforme pe care aplicația încă nu le cunoaște: le afișăm cu numele din Firebase.
        store.Delivery.filterKeys { it !in deliveryPlatforms }.forEach { (key, url) ->
            add(neutral.copy(label = key.replaceFirstChar { it.uppercase() }) to url)
        }
        if (store.Website.isNotBlank()) add(neutral.copy(label = "Site") to store.Website)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (store.Delivery.isNotEmpty()) {
                Text(text = "Livrare:", color = Color.Gray, fontSize = 13.sp)
            }
            chips.forEach { (platform, url) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(platform.background)
                        .clickable { onOpenLink(url) }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = platform.label,
                        color = platform.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreActionButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val gold = colorResource(R.color.gold)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 7.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) gold else colorResource(R.color.black2),
            contentColor = if (primary) Color.Black else gold,
            disabledContainerColor = colorResource(R.color.black2),
            disabledContentColor = Color.Gray
        ),
        modifier = modifier
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
