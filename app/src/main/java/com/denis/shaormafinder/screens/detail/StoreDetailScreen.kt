package com.denis.shaormafinder.screens.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denis.shaormafinder.R
import com.denis.shaormafinder.domain.OpeningHours
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.screens.common.OpenStatusBadge
import com.denis.shaormafinder.screens.common.RemoteStoreImage
import com.denis.shaormafinder.screens.common.formatDistance
import com.denis.shaormafinder.screens.map.StoreActionButton
import com.denis.shaormafinder.screens.map.StoreExtras
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState

/** Ecranul unui local: tot ce știm despre el, plus butoanele pentru drum, telefon, hartă și raportare. */
@Composable
fun StoreDetailScreen(
    store: StoreModel,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    onOpenMap: () -> Unit,
    onBackClick: () -> Unit,
    myXp: Int = 0,
    signIn: suspend (android.app.Activity) -> com.denis.shaormafinder.auth.AccountManager.Result,
    isAdmin: Boolean = false,
    blockedUsers: Set<String> = emptySet(),
    onBlockUser: (String) -> Unit = {},
    onFirstReview: (String) -> Int = { 0 }
) {
    val me by com.denis.shaormafinder.auth.AccountManager.user.collectAsState()
    val context = LocalContext.current
    val gold = colorResource(R.color.gold)
    val cardColor = colorResource(R.color.black3)
    val hasLocation = store.Latitude != 0.0 && store.Longitude != 0.0
    val weekRows = remember(store.Schedule, store.Hours) { OpeningHours.weekRows(store) }
    fun open(intent: Intent) = runCatching { context.startActivity(intent) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.black2))
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
    ) {
        // Poza mare, cu butoanele de înapoi și favorit deasupra.
        Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
            RemoteStoreImage(
                url = store.ImagePath,
                contentDescription = "Fotografie cu ${store.Title}",
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Înapoi", Color.White, onBackClick)
                RoundIconButton(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    if (isFavorite) "Scoate de la favorite" else "Adaugă la favorite",
                    gold,
                    onFavoriteClick
                )
            }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Nume, stare, distanță, preț
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(store.Title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OpenStatusBadge(store)
                    if (store.distanceToUser >= 0) {
                        Text("  ·  " + formatDistance(store.distanceToUser), color = gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (store.AvgPrice > 0) {
                    Text(
                        text = "${store.AvgPrice} lei" + store.PriceLabel.takeIf { it.isNotBlank() }?.let { " · ${it.replaceFirstChar { c -> c.lowercase() }}" }.orEmpty(),
                        color = Color.LightGray,
                        fontSize = 14.sp
                    )
                }
                if (store.Activity.isNotBlank()) {
                    Text(store.Activity, color = Color.LightGray, fontSize = 14.sp)
                }
            }

            // Butoanele principale
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StoreActionButton(
                    label = "Navighează",
                    icon = Icons.Default.Directions,
                    primary = true,
                    enabled = hasLocation,
                    modifier = Modifier.weight(1.4f)
                ) {
                    com.denis.shaormafinder.utils.PlayEngagement.onNavigationStarted(context)
                    open(Intent(Intent.ACTION_VIEW, Uri.parse(
                        "https://www.google.com/maps/dir/?api=1&destination=${store.Latitude},${store.Longitude}"
                    )))
                }
                StoreActionButton(
                    label = "Sună",
                    icon = Icons.Default.Call,
                    enabled = store.hasValidPhoneNumber(),
                    secondaryColor = cardColor,
                    modifier = Modifier.weight(1f)
                ) {
                    open(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${store.getCleanPhoneNumber()}")))
                }
                StoreActionButton(
                    label = "Trimite",
                    icon = Icons.Default.Share,
                    secondaryColor = cardColor,
                    modifier = Modifier.weight(1f)
                ) {
                    val text = "Hai la o shaorma la ${store.Title} (${store.Address})!\n" +
                            "https://www.google.com/maps/search/?api=1&query=${store.Latitude},${store.Longitude}\n\n" +
                            "Găsit cu Shaorma Finder: https://play.google.com/store/apps/details?id=${context.packageName}"
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    open(Intent.createChooser(share, "Trimite localul"))
                }
            }

            // Livrare și site
            if (store.Delivery.isNotEmpty() || store.Website.isNotBlank()) {
                StoreExtras(store = store, onOpenLink = { url -> open(Intent(Intent.ACTION_VIEW, Uri.parse(url))) })
            }

            // Ce găsești aici (Pui, Vită, Falafel...)
            if (store.Tags.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    store.Tags.take(5).forEach { tag ->
                        Text(
                            text = tag,
                            color = gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(cardColor)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Programul pe toată săptămâna; ziua de azi e evidențiată.
            if (weekRows.isNotEmpty()) {
                Section(icon = Icons.Default.Schedule, title = "Program", cardColor = cardColor, gold = gold) {
                    weekRows.forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(
                                text = row.label,
                                color = if (row.isToday) gold else Color.LightGray,
                                fontWeight = if (row.isToday) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = row.hours,
                                color = if (row.isToday) gold else Color.White,
                                fontWeight = if (row.isToday) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            // Adresa și o hartă mică; apăsarea deschide harta mare.
            Section(icon = Icons.Default.LocationOn, title = "Adresă", cardColor = cardColor, gold = gold) {
                Text(store.Address.ifBlank { store.ShortAddress }, color = Color.White, fontSize = 14.sp)
                if (hasLocation) {
                    Spacer(Modifier.height(10.dp))
                    MiniMap(store = store, onClick = onOpenMap)
                    Spacer(Modifier.height(10.dp))
                    StoreActionButton(
                        label = "Vezi pe hartă",
                        icon = Icons.Default.Map,
                        secondaryColor = Color(0xFF444444),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenMap
                    )
                }
            }

            // Recenziile utilizatorilor (nu de pe Google): media, a ta și lista pe pagini.
            // Localul e identificat prin oraș + cheie, ca în StoresByCity/{oraș}/{cheie}.
            if (store.firebaseKey.isNotEmpty() && store.CityKey.isNotEmpty()) {
                ReviewsSection(storePath = "${store.CityKey}/${store.firebaseKey}", myUid = me?.uid, myXp = myXp, cardColor = cardColor, gold = gold, signIn = signIn,
                    isAdmin = isAdmin, blocked = blockedUsers, onBlock = onBlockUser, onFirstReview = onFirstReview
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { com.denis.shaormafinder.utils.Feedback.reportStore(context, store) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Flag, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Text("  Preț, program sau poză greșită? Raportează", color = Color.Gray, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun Section(
    icon: ImageVector,
    title: String,
    cardColor: Color,
    gold: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardColor, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = gold, modifier = Modifier.size(18.dp))
            Text("  $title", color = gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

/** Hartă statică (lite mode): ieftină, fără gesturi; apăsarea deschide harta mare. */
@Composable
private fun MiniMap(store: StoreModel, onClick: () -> Unit) {
    val position = LatLng(store.Latitude, store.Longitude)
    val camera = rememberCameraPositionState { this.position = CameraPosition.fromLatLngZoom(position, 15f) }
    val marker = rememberMarkerState(position = position)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(10.dp))
    ) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            googleMapOptionsFactory = { GoogleMapOptions().liteMode(true) },
            uiSettings = MapUiSettings(mapToolbarEnabled = false, zoomControlsEnabled = false),
            onMapClick = { onClick() }
        ) {
            Marker(state = marker, title = store.Title, onClick = { onClick(); true })
        }
    }
}
