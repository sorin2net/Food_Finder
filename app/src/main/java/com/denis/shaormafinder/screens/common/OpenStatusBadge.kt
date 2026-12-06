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
import com.denis.shaormafinder.domain.ratingText
import androidx.compose.material.icons.filled.Star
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

/** "★ 4,7 Google · 38 lei shaorma de pui". Nu afișează nimic dacă localul nu are notă și nici preț. */
@Composable
fun RatingPriceLine(store: StoreModel, modifier: Modifier = Modifier, compact: Boolean = false) {
    val hasRating = store.Rating > 0
    val hasPrice = store.AvgPrice > 0
    if (!hasRating && !hasPrice) return
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (hasRating) {
            androidx.compose.material3.Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.Star,
                contentDescription = "Notă",
                tint = Color(0xFFF3C024),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = " " + store.ratingText() +
                        if (!compact && store.RatingSource.isNotBlank()) " " + store.RatingSource else "",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        if (hasRating && hasPrice) Text("  ·  ", color = Color.Gray, fontSize = 12.sp)
        if (hasPrice) {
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
