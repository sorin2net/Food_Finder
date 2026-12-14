package com.denis.shaormafinder.screens.moderation

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denis.shaormafinder.R
import com.denis.shaormafinder.auth.ReviewsRepository
import com.denis.shaormafinder.domain.Report
import com.denis.shaormafinder.domain.Reviews
import com.denis.shaormafinder.domain.StoreModel
import kotlinx.coroutines.launch

/**
 * Rapoartele trimise de utilizatori, doar pentru admin, cele mai noi întâi. Pentru fiecare: localul,
 * motivul, ce s-a raportat și butoanele „Deschide localul” (moderarea se face acolo, din „⋮”) și „Închide”.
 */
@Composable
fun ReportsScreen(
    findStore: (city: String, key: String) -> StoreModel?,
    onOpenStore: (StoreModel) -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val gold = colorResource(R.color.gold)
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf<List<Report>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(reload) {
        failed = false
        reports = null
        val list = ReviewsRepository.reports()
        if (list == null) failed = true else reports = list
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.black2))
            .statusBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBackClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Înapoi", tint = gold)
            }
            Text("Rapoarte", color = gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        val list = reports
        when {
            failed -> Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Nu am putut încărca rapoartele.", color = Color.Gray)
                TextButton(onClick = { reload++ }) { Text("Reîncearcă", color = gold) }
            }
            list == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = gold)
            }
            list.isEmpty() -> Text(
                "Nu e niciun raport deschis.",
                color = Color.Gray,
                modifier = Modifier.padding(24.dp)
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { report ->
                    ReportCard(
                        report = report,
                        store = findStore(report.city, report.storeKey),
                        gold = gold,
                        busy = busy,
                        onOpen = onOpenStore,
                        onClose = {
                            busy = true
                            scope.launch {
                                if (ReviewsRepository.closeReport(report.id)) {
                                    reports = reports?.filter { it.id != report.id }
                                    Toast.makeText(context, "Raportul a fost închis.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Nu am putut închide raportul. Verifică internetul.", Toast.LENGTH_SHORT).show()
                                }
                                busy = false
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportCard(
    report: Report,
    store: StoreModel?,
    gold: Color,
    busy: Boolean,
    onOpen: (StoreModel) -> Unit,
    onClose: () -> Unit
) {
    // Ce s-a raportat (numele autorului și textul): citit separat, pentru fiecare raport.
    var content by remember(report.id) { mutableStateOf<Pair<String, String>?>(null) }
    var loaded by remember(report.id) { mutableStateOf(false) }
    LaunchedEffect(report.id) {
        content = ReviewsRepository.reportedText(report)
        loaded = true
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colorResource(R.color.black3))
            .padding(12.dp)
    ) {
        Text(store?.Title ?: report.storePath, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(
            (if (report.replyId != null) "Răspuns raportat" else "Recenzie raportată") + " · " + Reviews.dateLabel(report.createdAt),
            color = Color.Gray, fontSize = 12.sp
        )
        Spacer(Modifier.height(6.dp))
        Text("Motiv: ${report.reason}", color = gold, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        val c = content
        Text(
            when {
                !loaded -> "Se încarcă..."
                c == null -> "Conținutul nu mai există (a fost șters)."
                else -> "${c.first}: ${c.second}"
            },
            color = Color.White, fontSize = 13.sp
        )
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            if (store != null) {
                TextButton(onClick = { onOpen(store) }, enabled = !busy) { Text("Deschide localul", color = gold) }
            }
            TextButton(onClick = onClose, enabled = !busy) { Text("Închide raportul", color = Color.Gray) }
        }
    }
}
