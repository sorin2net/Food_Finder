package com.denis.shaormafinder.screens.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.denis.shaormafinder.R
import com.denis.shaormafinder.auth.ReviewsRepository
import com.denis.shaormafinder.domain.Leaderboard
import com.denis.shaormafinder.domain.Review
import com.denis.shaormafinder.domain.ReviewStats
import com.denis.shaormafinder.domain.Reviews
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Recenziile unui local: media, recenzia ta (dacă ai una) și lista pe pagini de câte 10,
 * cele mai noi întâi. Pagina următoare se citește doar când apeși „Mai vechi”.
 * Nu se afișează niciodată ratinguri sau recenzii de pe Google.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewsSection(storePath: String, myUid: String?, myXp: Int, cardColor: Color, gold: Color) {
    var stats by remember(storePath) { mutableStateOf<ReviewStats?>(null) }
    var hidden by remember(storePath) { mutableStateOf(emptySet<String>()) }
    var mine by remember(storePath) { mutableStateOf<Review?>(null) }
    // Paginile deja citite (înapoi nu mai citim nimic) și de unde continuă fiecare.
    var pages by remember(storePath) { mutableStateOf<List<ReviewsRepository.Page>>(emptyList()) }
    var index by remember(storePath) { mutableIntStateOf(0) }
    var loading by remember(storePath) { mutableStateOf(true) }
    var failed by remember(storePath) { mutableStateOf(false) }
    var reload by remember(storePath) { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // După schimbarea paginii, ecranul urcă la începutul recenziilor (altfel rămâi la butoane).
    val top = remember { BringIntoViewRequester() }
    var paged by remember(storePath) { mutableStateOf(false) }
    LaunchedEffect(index) { if (paged) top.bringIntoView() }

    LaunchedEffect(storePath, myUid, reload) {
        loading = true
        failed = false
        coroutineScope {
            val s = async { ReviewsRepository.stats(storePath) }
            val h = async { ReviewsRepository.hidden(storePath) }
            val m = async { myUid?.let { ReviewsRepository.mine(storePath, it) } }
            val p = async { ReviewsRepository.page(storePath, null) }
            val first = p.await()
            stats = s.await()
            hidden = h.await()
            mine = m.await()
            if (first == null || stats == null) failed = true else { pages = listOf(first); index = 0 }
        }
        loading = false
    }

    fun older() {
        if (index + 1 < pages.size) { paged = true; index++; return }
        val from = pages.getOrNull(index)?.takeIf { it.hasMore }?.next ?: return
        loading = true
        scope.launch {
            val next = ReviewsRepository.page(storePath, from)
            if (next != null) {
                pages = pages + next
                paged = true
                index = pages.size - 1
            }
            loading = false
        }
    }

    Section(icon = Icons.Default.RateReview, title = "Recenzii", cardColor = cardColor, gold = gold) {
        when {
            failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("Nu am putut încărca recenziile.", color = Color.Gray, fontSize = 13.sp)
                TextButton(onClick = { reload++ }) { Text("Reîncearcă", color = gold) }
            }
            pages.isEmpty() -> Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = gold, modifier = Modifier.size(26.dp))
            }
            else -> {
                Box(Modifier.bringIntoViewRequester(top)) { AverageRow(stats, gold) }
                mine?.let {
                    Spacer(Modifier.height(10.dp))
                    Text("Recenzia ta", color = gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    ReviewCard(it, rank = Leaderboard.visibleRank(it.xp, myXp), isMine = true, gold = gold)
                }
                val page = pages[index]
                val shown = Reviews.visible(page.reviews, hidden, myUid)
                shown.forEach { review ->
                    Spacer(Modifier.height(10.dp))
                    ReviewCard(review, rank = Leaderboard.visibleRank(review.xp, myXp), isMine = false, gold = gold)
                }
                val canOlder = index + 1 < pages.size || page.hasMore
                if (index > 0 || canOlder) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { paged = true; index-- }, enabled = index > 0 && !loading) {
                            Text("‹ Mai noi", color = if (index > 0) gold else Color.DarkGray)
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (loading) CircularProgressIndicator(color = gold, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("Pagina ${index + 1}", color = Color.Gray, fontSize = 13.sp)
                        }
                        TextButton(onClick = { older() }, enabled = canOlder && !loading) {
                            Text("Mai vechi ›", color = if (canOlder) gold else Color.DarkGray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AverageRow(stats: ReviewStats?, gold: Color) {
    val label = Reviews.averageLabel(stats)
    if (label == null) {
        Text("Încă nu sunt recenzii la acest local.", color = Color.Gray, fontSize = 14.sp)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        Column {
            Stars(Reviews.fullStars(stats), gold, 18.dp)
            Text(Reviews.countLabel(stats!!.count), color = Color.Gray, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Stars(full: Int, gold: Color, size: Dp) {
    Row {
        for (i in 1..5) {
            Icon(
                if (i <= full) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = null,
                tint = if (i <= full) gold else Color.Gray,
                modifier = Modifier.size(size)
            )
        }
    }
}

@Composable
private fun ReviewCard(review: Review, rank: String, isMine: Boolean, gold: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isMine) gold.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.18f))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color.Gray)) {
                AsyncImage(
                    model = review.photoUrl?.takeIf { it.isNotBlank() } ?: R.drawable.profile,
                    placeholder = painterResource(R.drawable.profile),
                    error = painterResource(R.drawable.profile),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    if (isMine) "${review.name} (tu)" else review.name,
                    color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(rank, color = Color.Gray, fontSize = 12.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stars(review.stars, gold, 15.dp)
            Text("  ${Reviews.dateLabel(review.updatedAt)}", color = Color.Gray, fontSize = 12.sp)
        }
        if (review.text.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(review.text, color = Color.White, fontSize = 14.sp)
        }
    }
}
