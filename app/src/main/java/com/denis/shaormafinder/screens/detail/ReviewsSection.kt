package com.denis.shaormafinder.screens.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.denis.shaormafinder.R
import android.widget.Toast
import com.denis.shaormafinder.auth.AccountManager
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
fun ReviewsSection(
    storePath: String,
    myUid: String?,
    myXp: Int,
    cardColor: Color,
    gold: Color,
    signIn: suspend (android.app.Activity) -> AccountManager.Result
) {
    val context = LocalContext.current
    // Editorul (recenzie nouă sau modificarea celei existente) și confirmarea ștergerii.
    var editing by remember(storePath) { mutableStateOf(false) }
    var confirmDelete by remember(storePath) { mutableStateOf(false) }
    var busy by remember(storePath) { mutableStateOf(false) }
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
        // Alt cont (sau deconectare): nu mai arătăm recenzia contului de dinainte cât timp se încarcă.
        if (mine?.uid != myUid) mine = null
        coroutineScope {
            val s = async { ReviewsRepository.stats(storePath) }
            val h = async { ReviewsRepository.hidden(storePath) }
            val m = async { myUid?.let { ReviewsRepository.mine(storePath, it) } }
            val p = async { ReviewsRepository.page(storePath, null) }
            val first = p.await()
            stats = s.await()
            val hiddenNow = h.await()
            mine = m.await()
            if (first == null || stats == null || hiddenNow == null) failed = true
            else { hidden = hiddenNow; pages = listOf(first); index = 0 }
        }
        loading = false
    }

    fun applyResult(result: ReviewsRepository.WriteResult, okText: String): Boolean {
        val message = when (result) {
            is ReviewsRepository.WriteResult.Done -> {
                mine = result.mine
                result.stats?.let { stats = it }
                okText
            }
            ReviewsRepository.WriteResult.TooSoon -> "Așteaptă câteva secunde și încearcă din nou."
            ReviewsRepository.WriteResult.NoProfile -> "Profilul tău încă se salvează. Încearcă din nou peste câteva secunde."
            ReviewsRepository.WriteResult.Banned -> "Contul tău nu mai poate scrie recenzii."
            ReviewsRepository.WriteResult.Failed -> "Nu am putut salva. Verifică internetul și încearcă din nou."
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        return result is ReviewsRepository.WriteResult.Done
    }

    fun save(stars: Int, text: String) {
        val uid = myUid ?: return
        busy = true
        scope.launch {
            val ok = applyResult(ReviewsRepository.save(storePath, uid, stars, text), "Recenzia a fost salvată.")
            if (ok) editing = false
            busy = false
        }
    }

    fun delete() {
        val uid = myUid ?: return
        busy = true
        scope.launch {
            if (applyResult(ReviewsRepository.delete(storePath, uid), "Recenzia a fost ștearsă.")) confirmDelete = false
            busy = false
        }
    }

    if (editing) {
        ReviewEditor(
            initial = mine,
            saving = busy,
            gold = gold,
            onSave = ::save,
            onDismiss = { if (!busy) editing = false }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            containerColor = colorResource(R.color.black3),
            title = { Text("Ștergi recenzia?", color = gold) },
            text = { Text("Se șterg și răspunsurile de sub ea. Nu se poate anula.", color = Color.White) },
            confirmButton = {
                TextButton(onClick = ::delete, enabled = !busy) { Text(if (busy) "Se șterge..." else "Șterge", color = Color(0xFFE57373)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }, enabled = !busy) { Text("Anulează", color = Color.Gray) } }
        )
    }

    fun older() {
        if (index + 1 < pages.size) { paged = true; index++; return }
        val from = pages.getOrNull(index)?.takeIf { it.hasMore }?.next ?: return
        loading = true
        scope.launch {
            val next = ReviewsRepository.page(storePath, from)
            when {
                next == null -> Toast.makeText(context, "Nu am putut încărca pagina. Încearcă din nou.", Toast.LENGTH_SHORT).show()
                // Pagina anterioară avea fix 10: nu mai e nimic mai vechi.
                next.reviews.isEmpty() -> pages = pages.toMutableList().also { it[index] = it[index].copy(hasMore = false) }
                else -> {
                    pages = pages + next
                    paged = true
                    index = pages.size - 1
                }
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
                val my = mine
                when {
                    myUid == null -> {
                        Spacer(Modifier.height(10.dp))
                        SignInButton(gold = gold, signIn = signIn)
                    }
                    my == null -> {
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { editing = true },
                            colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Scrie o recenzie", fontWeight = FontWeight.Bold) }
                    }
                    else -> {
                        Spacer(Modifier.height(10.dp))
                        Text("Recenzia ta", color = gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        ReviewCard(my, rank = Leaderboard.visibleRank(my.xp, myXp), isMine = true, gold = gold)
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { editing = true }, enabled = !busy) { Text("Editează", color = gold) }
                            TextButton(onClick = { confirmDelete = true }, enabled = !busy) { Text("Șterge", color = Color(0xFFE57373)) }
                        }
                    }
                }
                val page = pages[index]
                val shown = Reviews.visible(page.reviews, hidden, myUid)
                shown.forEach { review ->
                    Spacer(Modifier.height(10.dp))
                    ReviewCard(review, rank = Leaderboard.visibleRank(review.xp, myXp), isMine = false, gold = gold)
                }
                // Din media știm câte recenzii sunt în total: dacă le-am citit deja pe toate, nu mai oferim „Mai vechi”.
                val loaded = pages.sumOf { it.reviews.size }
                val canOlder = index + 1 < pages.size || (page.hasMore && (stats?.count ?: Int.MAX_VALUE) > loaded)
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

/** Pentru cine nu e conectat: conectarea cu Google direct de aici (aceeași ca din Profil). */
@Composable
private fun SignInButton(gold: Color, signIn: suspend (android.app.Activity) -> AccountManager.Result) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = {
            val act = activity ?: return@OutlinedButton
            busy = true
            scope.launch {
                when (val result = signIn(act)) {
                    is AccountManager.Result.Success -> Toast.makeText(context, "Te-ai conectat!", Toast.LENGTH_SHORT).show()
                    is AccountManager.Result.Failed -> Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    else -> Unit
                }
                busy = false
            }
        },
        enabled = !busy && activity != null,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, gold),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(if (busy) "Se conectează..." else "Conectează-te cu Google ca să scrii o recenzie", color = gold, textAlign = TextAlign.Center)
    }
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Scrierea sau modificarea recenziei: stele (obligatoriu) și text (opțional, max 500). */
@Composable
private fun ReviewEditor(initial: Review?, saving: Boolean, gold: Color, onSave: (Int, String) -> Unit, onDismiss: () -> Unit) {
    var stars by remember { mutableIntStateOf(initial?.stars ?: 0) }
    var text by remember { mutableStateOf(initial?.text ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorResource(R.color.black3),
        title = { Text(if (initial == null) "Scrie o recenzie" else "Modifică recenzia", color = gold) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    for (i in 1..5) {
                        IconButton(onClick = { stars = i }, enabled = !saving) {
                            Icon(
                                if (i <= stars) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = "$i stele",
                                tint = if (i <= stars) gold else Color.Gray,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
                Text(
                    if (stars == 0) "Alege câte stele dai." else STAR_LABELS[stars - 1],
                    color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(Reviews.MAX_TEXT) },
                    enabled = !saving,
                    placeholder = { Text("Ce ți-a plăcut sau nu? (opțional)") },
                    supportingText = { Text("${text.length}/${Reviews.MAX_TEXT}", textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth()) },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        disabledTextColor = Color.LightGray,
                        focusedBorderColor = gold,
                        unfocusedBorderColor = Color.Gray,
                        cursorColor = gold,
                        focusedPlaceholderColor = Color.Gray,
                        unfocusedPlaceholderColor = Color.Gray,
                        focusedSupportingTextColor = Color.Gray,
                        unfocusedSupportingTextColor = Color.Gray
                    ),
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Recenzia apare cu numele și poza din profilul tău.",
                    color = Color.Gray, fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(stars, text) }, enabled = stars in 1..5 && !saving) {
                Text(if (saving) "Se salvează..." else "Salvează", color = if (stars in 1..5) gold else Color.Gray)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Anulează", color = Color.Gray) } }
    )
}

private val STAR_LABELS = listOf("Slabă", "Așa și așa", "Bună", "Foarte bună", "Excelentă")
