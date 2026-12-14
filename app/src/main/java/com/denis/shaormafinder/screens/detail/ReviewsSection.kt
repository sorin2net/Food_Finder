package com.denis.shaormafinder.screens.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.denis.shaormafinder.domain.Reply
import com.denis.shaormafinder.domain.Review
import com.denis.shaormafinder.domain.ReviewStats
import com.denis.shaormafinder.domain.Reviews
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Recenziile unui local: media, recenzia ta (dacă ai una) și lista pe pagini de câte 10,
 * cele mai noi întâi. Pagina următoare se citește doar când apeși „Mai vechi”.
 * Sub fiecare recenzie: răspunsurile (primele 2, apoi „Vezi toate”) și „Răspunde” pentru cine e conectat.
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
    signIn: suspend (android.app.Activity) -> AccountManager.Result,
    // Adminul vede și ce e ascuns (marcat) și are în meniu Ascunde, Șterge, Blocare cont.
    isAdmin: Boolean = false,
    // Utilizatorii blocați de tine pe acest telefon: nu le arătăm recenziile și răspunsurile.
    blocked: Set<String> = emptySet(),
    onBlock: (String) -> Unit = {},
    // Prima recenzie la acest local: dă XP și întoarce câte puncte (0 dacă nu).
    onFirstReview: (String) -> Int = { 0 }
) {
    val context = LocalContext.current
    // Editorul (recenzie nouă sau modificarea celei existente) și confirmarea ștergerii.
    var editing by remember(storePath) { mutableStateOf(false) }
    var confirmDelete by remember(storePath) { mutableStateOf(false) }
    var busy by remember(storePath) { mutableStateOf(false) }
    var stats by remember(storePath) { mutableStateOf<ReviewStats?>(null) }
    var hidden by remember(storePath) { mutableStateOf(emptySet<String>()) }
    var mine by remember(storePath) { mutableStateOf<Review?>(null) }
    // Răspunsurile localului, după recenzia la care răspund; recenzia la care scrii acum un răspuns;
    // răspunsul de șters (așteaptă confirmarea); recenziile cu toate răspunsurile desfăcute.
    var replies by remember(storePath) { mutableStateOf<Map<String, List<Reply>>>(emptyMap()) }
    var replyTo by remember(storePath) { mutableStateOf<Review?>(null) }
    var replyToDelete by remember(storePath) { mutableStateOf<Reply?>(null) }
    var expanded by remember(storePath) { mutableStateOf(emptySet<String>()) }
    // Ferestrele de raportare, blocare și moderare: ce recenzie (și, eventual, ce răspuns) privesc.
    var reportTarget by remember(storePath) { mutableStateOf<Pair<Review, Reply?>?>(null) }
    var blockTarget by remember(storePath) { mutableStateOf<Pair<String, String>?>(null) }
    var banTarget by remember(storePath) { mutableStateOf<Pair<String, String>?>(null) }
    var adminDeleteReview by remember(storePath) { mutableStateOf<Review?>(null) }
    var adminDeleteReply by remember(storePath) { mutableStateOf<Reply?>(null) }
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
    // Dacă nu s-au putut încărca și revine internetul, reîncercăm singuri (după câteva secunde, cât se reconectează Firebase).
    val reconnects by com.denis.shaormafinder.utils.NetworkReconnects.count(context).collectAsState()
    LaunchedEffect(reconnects) {
        if (reconnects > 0 && failed) {
            kotlinx.coroutines.delay(5_000)
            if (failed) reload++
        }
    }

    LaunchedEffect(storePath, myUid, reload) {
        loading = true
        failed = false
        // Alt cont (sau deconectare): nu mai arătăm recenzia contului de dinainte cât timp se încarcă.
        if (mine?.uid != myUid) mine = null
        coroutineScope {
            val s = async { ReviewsRepository.stats(storePath) }
            val h = async { ReviewsRepository.hidden(storePath) }
            val m = async { myUid?.let { ReviewsRepository.myReview(storePath, it) } ?: Result.success(null) }
            val p = async { ReviewsRepository.page(storePath, null) }
            val r = async { ReviewsRepository.replies(storePath) }
            val first = p.await()
            stats = s.await()
            val hiddenNow = h.await()
            val repliesNow = r.await()
            // Dacă recenzia ta nu s-a putut citi, nu arătăm „Scrie o recenzie” (ar suprascrie-o pe cea existentă).
            val mineNow = m.await()
            if (mineNow.isSuccess) mine = mineNow.getOrNull()
            if (first == null || stats == null || hiddenNow == null || repliesNow == null || mineNow.isFailure) failed = true
            else { hidden = hiddenNow; replies = repliesNow; pages = listOf(first); index = 0 }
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
            is ReviewsRepository.WriteResult.ReplyDone -> {
                result.replies?.let { replies = it }
                okText
            }
            ReviewsRepository.WriteResult.Reported -> okText
            ReviewsRepository.WriteResult.TooSoon -> "Încearcă din nou peste câteva secunde."
            ReviewsRepository.WriteResult.NoProfile -> "Profilul încă se salvează. Încearcă din nou."
            ReviewsRepository.WriteResult.Banned -> "Contul tău nu mai poate scrie."
            ReviewsRepository.WriteResult.Failed -> "Nu am putut salva. Verifică internetul."
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        return result is ReviewsRepository.WriteResult.Done || result is ReviewsRepository.WriteResult.ReplyDone ||
            result == ReviewsRepository.WriteResult.Reported
    }

    fun save(stars: Int, text: String) {
        val uid = myUid ?: return
        busy = true
        scope.launch {
            val result = ReviewsRepository.save(storePath, uid, stars, text)
            // XP doar dacă pe server nu era deja o recenzie a ta (nu după ce arată ecranul).
            val xp = if (result is ReviewsRepository.WriteResult.Done && result.created) onFirstReview(storePath) else 0
            val ok = applyResult(result, if (xp > 0) "Recenzia a fost salvată. +$xp XP" else "Recenzia a fost salvată.")
            if (ok) editing = false
            busy = false
        }
    }

    fun delete() {
        val uid = myUid ?: return
        busy = true
        scope.launch {
            if (applyResult(ReviewsRepository.delete(storePath, uid), "Recenzia a fost ștearsă.")) {
                confirmDelete = false
                // Răspunsurile de sub ea s-au șters odată cu ea.
                replies = replies - uid
            }
            busy = false
        }
    }

    fun sendReply(review: Review, text: String) {
        val uid = myUid ?: return
        busy = true
        scope.launch {
            val result = ReviewsRepository.reply(storePath, review.uid, uid, text)
            if (applyResult(result, "Răspunsul a fost trimis.")) {
                // Recitirea n-a mers: adăugăm răspunsul scris, ca să se vadă oricum.
                val done = result as ReviewsRepository.WriteResult.ReplyDone
                if (done.replies == null && done.reply != null) {
                    replies = replies + (review.uid to (replies[review.uid].orEmpty() + done.reply))
                }
                expanded = expanded + review.uid
                replyTo = null
            }
            busy = false
        }
    }

    fun deleteReply(reply: Reply) {
        val uid = myUid ?: return
        busy = true
        scope.launch {
            val result = ReviewsRepository.deleteReply(storePath, reply, uid)
            if (applyResult(result, "Răspunsul a fost șters.")) {
                if ((result as ReviewsRepository.WriteResult.ReplyDone).replies == null) {
                    replies = replies + (reply.reviewUid to replies[reply.reviewUid].orEmpty().filter { it.id != reply.id })
                }
                replyToDelete = null
            }
            busy = false
        }
    }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun sendReport(review: Review, reply: Reply?, reason: String) {
        val uid = myUid ?: return
        busy = true
        scope.launch {
            val result = ReviewsRepository.report(storePath, review.uid, reply?.id, uid, reason)
            if (applyResult(result, "Mulțumim! Un moderator va verifica.")) reportTarget = null
            busy = false
        }
    }

    // ---------- Admin ----------

    fun toggleHidden(id: String) {
        val hide = id !in hidden
        busy = true
        scope.launch {
            if (ReviewsRepository.setHidden(storePath, id, hide)) {
                hidden = if (hide) hidden + id else hidden - id
                toast(if (hide) "Ascuns: ceilalți nu îl mai văd." else "Arătat din nou.")
            } else toast("Nu am putut salva. Verifică internetul.")
            busy = false
        }
    }

    fun deleteReviewAsAdmin(review: Review) {
        busy = true
        scope.launch {
            val newStats = ReviewsRepository.adminDeleteReview(storePath, review.uid)
            if (newStats != null) {
                stats = newStats
                pages = pages.map { page -> page.copy(reviews = page.reviews.filter { it.uid != review.uid }) }
                replies = replies - review.uid
                hidden = hidden - review.uid
                if (mine?.uid == review.uid) mine = null
                adminDeleteReview = null
                toast("Recenzia a fost ștearsă.")
            } else toast("Nu am putut șterge. Verifică internetul.")
            busy = false
        }
    }

    fun deleteReplyAsAdmin(reply: Reply) {
        busy = true
        scope.launch {
            if (ReviewsRepository.adminDeleteReply(storePath, reply)) {
                replies = replies + (reply.reviewUid to replies[reply.reviewUid].orEmpty().filter { it.id != reply.id })
                hidden = hidden - reply.id
                adminDeleteReply = null
                toast("Răspunsul a fost șters.")
            } else toast("Nu am putut șterge. Verifică internetul.")
            busy = false
        }
    }

    /** Opțiunile din „⋮”: raportare și blocare pentru conținutul altora, moderare pentru admin. */
    fun menuFor(review: Review, reply: Reply?): List<MenuItem> {
        val authorUid = reply?.uid ?: review.uid
        val authorName = reply?.name ?: review.name
        val id = reply?.id ?: review.uid
        val items = mutableListOf<MenuItem>()
        if (authorUid != myUid) {
            items += MenuItem("Raportează") {
                if (myUid == null) toast("Conectează-te cu Google ca să raportezi.") else reportTarget = review to reply
            }
            items += MenuItem("Blochează utilizatorul") { blockTarget = authorUid to authorName }
        }
        if (isAdmin) {
            items += MenuItem(if (id in hidden) "Moderator: arată din nou" else "Moderator: ascunde") { toggleHidden(id) }
            if (reply == null) items += MenuItem("Moderator: șterge recenzia", danger = true) { adminDeleteReview = review }
            else if (reply.uid != myUid) items += MenuItem("Moderator: șterge răspunsul", danger = true) { adminDeleteReply = reply }
            if (authorUid != myUid) items += MenuItem("Moderator: blocare cont") { banTarget = authorUid to authorName }
        }
        return items
    }

    reportTarget?.let { (review, reply) ->
        ReportDialog(
            what = if (reply != null) "răspunsul lui ${reply.name}" else "recenzia lui ${review.name}",
            busy = busy,
            gold = gold,
            onSend = { sendReport(review, reply, it) },
            onDismiss = { if (!busy) reportTarget = null }
        )
    }
    blockTarget?.let { (uid, name) ->
        ConfirmDialog(
            title = "Blochezi pe $name?",
            text = "Nu-i mai vezi recenziile și răspunsurile.",
            confirm = "Blochează",
            busy = false,
            gold = gold,
            onConfirm = {
                onBlock(uid)
                blockTarget = null
                toast("Nu mai vezi ce scrie $name.")
            },
            onDismiss = { blockTarget = null }
        )
    }
    banTarget?.let { (uid, name) ->
        BanDialog(uid = uid, name = name, gold = gold, onDone = { toast(it); banTarget = null }, onDismiss = { banTarget = null })
    }
    adminDeleteReview?.let { review ->
        ConfirmDialog(
            title = "Ștergi recenzia lui ${review.name}?",
            text = "Se șterg și răspunsurile de sub ea.",
            confirm = "Șterge",
            busy = busy,
            gold = gold,
            onConfirm = { deleteReviewAsAdmin(review) },
            onDismiss = { adminDeleteReview = null }
        )
    }
    adminDeleteReply?.let { reply ->
        ConfirmDialog(
            title = "Ștergi răspunsul lui ${reply.name}?",
            text = "Nu se poate anula.",
            confirm = "Șterge",
            busy = busy,
            gold = gold,
            onConfirm = { deleteReplyAsAdmin(reply) },
            onDismiss = { adminDeleteReply = null }
        )
    }

    // Ce nu arătăm: ascunsele de admin (adminul le vede, marcate) și cele de la utilizatorii blocați de tine.
    val hiddenForMe = if (isAdmin) emptySet() else hidden

    replyTo?.let { review ->
        ReplyEditor(
            to = review.name,
            sending = busy,
            gold = gold,
            onSend = { sendReply(review, it) },
            onDismiss = { if (!busy) replyTo = null }
        )
    }
    replyToDelete?.let { reply ->
        AlertDialog(
            onDismissRequest = { if (!busy) replyToDelete = null },
            containerColor = colorResource(R.color.black3),
            title = { Text("Ștergi răspunsul?", color = gold) },
            text = { Text("Nu se poate anula.", color = Color.White) },
            confirmButton = {
                TextButton(onClick = { deleteReply(reply) }, enabled = !busy) { Text(if (busy) "Se șterge..." else "Șterge", color = Color(0xFFE57373)) }
            },
            dismissButton = { TextButton(onClick = { replyToDelete = null }, enabled = !busy) { Text("Anulează", color = Color.Gray) } }
        )
    }

    @Composable
    fun Thread(review: Review, replyButton: Boolean = true) {
        RepliesBlock(
            review = review,
            replies = Reviews.visibleReplies(replies[review.uid], hiddenForMe, blocked),
            hidden = if (isAdmin) hidden else emptySet(),
            menuFor = { menuFor(review, it) },
            myUid = myUid,
            expanded = review.uid in expanded,
            busy = busy,
            gold = gold,
            onToggle = { expanded = if (review.uid in expanded) expanded - review.uid else expanded + review.uid },
            onReply = { replyTo = review },
            onDelete = { replyToDelete = it },
            replyButton = replyButton
        )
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
            text = { Text("Se șterg și răspunsurile de sub ea.", color = Color.White) },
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
                        ReviewCard(
                            my, rank = Leaderboard.visibleRank(my.xp, myXp), isMine = true, gold = gold,
                            // Autorul află că recenzia lui e ascunsă, ca să nu creadă că ceilalți o văd.
                            tag = if (my.uid in hidden) "Ascunsă de moderator: ceilalți nu o văd." else null,
                            menu = { ItemMenu(menuFor(my, null), enabled = !busy) }
                        )
                        // La recenzia ta, „Răspunde” stă pe același rând cu Editează și Șterge.
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { replyTo = my }, enabled = !busy) { Text("Răspunde", color = gold) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { editing = true }, enabled = !busy) { Text("Editează", color = gold) }
                            TextButton(onClick = { confirmDelete = true }, enabled = !busy) { Text("Șterge", color = Color(0xFFE57373)) }
                        }
                        Thread(my, replyButton = false)
                    }
                }
                val page = pages[index]
                val shown = Reviews.visible(page.reviews, hiddenForMe, myUid, blocked)
                shown.forEach { review ->
                    Spacer(Modifier.height(10.dp))
                    ReviewCard(
                        review, rank = Leaderboard.visibleRank(review.xp, myXp), isMine = false, gold = gold,
                        tag = if (review.uid in hidden) "Ascunsă (o vezi doar tu, ca moderator)" else null,
                        menu = { ItemMenu(menuFor(review, null), enabled = !busy) }
                    )
                    Thread(review)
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
private fun ReviewCard(
    review: Review,
    rank: String,
    isMine: Boolean,
    gold: Color,
    tag: String? = null,
    menu: @Composable () -> Unit = {}
) {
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
            menu()
        }
        if (tag != null) Text(tag, color = DangerRed, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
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

/**
 * Răspunsurile de sub o recenzie, cele mai vechi întâi: primele [Reviews.REPLIES_SHOWN], restul la „Vezi toate”.
 * „Răspunde” doar pentru cine e conectat; „Șterge” doar la răspunsurile tale.
 */
@Composable
private fun RepliesBlock(
    review: Review,
    replies: List<Reply>,
    myUid: String?,
    expanded: Boolean,
    busy: Boolean,
    gold: Color,
    onToggle: () -> Unit,
    onReply: () -> Unit,
    onDelete: (Reply) -> Unit,
    hidden: Set<String>,
    menuFor: (Reply) -> List<MenuItem>,
    replyButton: Boolean = true
) {
    val showReply = replyButton && myUid != null
    if (replies.isEmpty() && !showReply) return
    Column(Modifier.fillMaxWidth().padding(start = 18.dp)) {
        val shown = if (expanded) replies else replies.take(Reviews.REPLIES_SHOWN)
        shown.forEach { reply ->
            Spacer(Modifier.height(6.dp))
            ReplyCard(
                reply, isAuthor = reply.uid == review.uid, isMine = reply.uid == myUid, busy = busy, gold = gold,
                onDelete = { onDelete(reply) },
                tag = if (reply.id in hidden) "Ascuns (îl vezi doar tu, ca moderator)" else null,
                menu = { ItemMenu(menuFor(reply), enabled = !busy) }
            )
        }
        val showToggle = replies.size > Reviews.REPLIES_SHOWN
        if (!showToggle && !showReply) return@Column
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (showToggle) {
                TextButton(onClick = onToggle) {
                    Text(
                        if (expanded) "Ascunde răspunsurile" else "Vezi toate cele ${Reviews.replyCountLabel(replies.size)}",
                        color = gold, fontSize = 13.sp
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (showReply) {
                TextButton(onClick = onReply, enabled = !busy) { Text("Răspunde", color = gold, fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun ReplyCard(
    reply: Reply,
    isAuthor: Boolean,
    isMine: Boolean,
    busy: Boolean,
    gold: Color,
    onDelete: () -> Unit,
    tag: String? = null,
    menu: @Composable () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isMine) gold.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    reply.name + if (isMine) " (tu)" else "",
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                )
                if (isAuthor) Text("  autorul recenziei", color = gold, fontSize = 11.sp, maxLines = 1)
            }
            menu()
        }
        if (tag != null) Text(tag, color = DangerRed, fontSize = 11.sp)
        Text(Reviews.dateLabel(reply.createdAt), color = Color.Gray, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(reply.text, color = Color.White, fontSize = 13.sp)
        if (isMine) {
            Text(
                "Șterge",
                color = if (busy) Color.DarkGray else Color(0xFFE57373),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = !busy, onClick = onDelete)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/** Sub editoare: cine publică acceptă Termenii (cerință Google Play pentru conținutul scris de utilizatori). */
@Composable
private fun TermsNote(gold: Color) {
    val context = LocalContext.current
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            append("Publicând, accepți ")
            pushStyle(androidx.compose.ui.text.SpanStyle(color = gold, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
            append("Termenii")
            pop()
            append(".")
        },
        color = Color.Gray, fontSize = 12.sp,
        modifier = Modifier
            .padding(top = 6.dp)
            .clickable {
                runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.denis.shaormafinder.screens.dashboard.TERMS_URL))) }
            }
    )
}

/** Scrierea unui răspuns: text obligatoriu, cel mult 300 de caractere. */
@Composable
private fun ReplyEditor(to: String, sending: Boolean, gold: Color, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val ok = Reviews.cleanReply(text).isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorResource(R.color.black3),
        title = { Text("Răspunde lui $to", color = gold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(Reviews.MAX_REPLY) },
                    enabled = !sending,
                    placeholder = { Text("Scrie răspunsul") },
                    supportingText = { Text("${text.length}/${Reviews.MAX_REPLY}", textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth()) },
                    minLines = 2,
                    maxLines = 5,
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
                    modifier = Modifier.fillMaxWidth()
                )
                TermsNote(gold)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(text) }, enabled = ok && !sending) {
                Text(if (sending) "Se trimite..." else "Trimite", color = if (ok) gold else Color.Gray)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !sending) { Text("Anulează", color = Color.Gray) } }
    )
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
                TermsNote(gold)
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
