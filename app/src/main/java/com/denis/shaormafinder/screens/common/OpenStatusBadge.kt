package com.denis.shaormafinder.screens.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denis.shaormafinder.domain.OpeningHours
import com.denis.shaormafinder.domain.StoreModel
import java.util.Locale

private val OpenGreen = Color(0xFF4CAF50)
private val SoonOrange = Color(0xFFFF9800)
private val ClosedRed = Color(0xFFE57373)

/** "● Deschis acum" / "● Se închide curând" / "● Închis acum". Nu afișează nimic dacă programul e necunoscut. */
@Composable
fun OpenStatusBadge(store: StoreModel, modifier: Modifier = Modifier) {
    val status = OpeningHours.statusFor(store) ?: return
    val (label, color) = when (status) {
        OpeningHours.Status.OPEN -> "Deschis acum" to OpenGreen
        OpeningHours.Status.CLOSING_SOON -> "Se închide curând" to SoonOrange
        OpeningHours.Status.CLOSED -> "Închis acum" to ClosedRed
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(start = 5.dp)
        )
    }
}

fun formatDistance(meters: Float): String =
    if (meters < 1000) "${meters.toInt()} m distanță"
    else String.format(Locale("ro", "RO"), "%.1f km distanță", meters / 1000)

/** "38 lei shaorma de pui". Nu afișează nimic dacă localul nu are preț. */
@Composable
fun PriceLine(store: StoreModel, modifier: Modifier = Modifier, compact: Boolean = false) {
    if (store.AvgPrice <= 0) return
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        run {
            // Suma e mereu vizibilă; doar descrierea produsului se poate scurta cu "...".
            Text(
                text = "${store.AvgPrice} lei",
                color = Color(0xFFF3C024),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (!compact && store.PriceLabel.isNotBlank()) {
                Text(
                    text = " " + store.PriceLabel.replaceFirstChar { it.lowercase() },
                    color = Color.LightGray,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}
