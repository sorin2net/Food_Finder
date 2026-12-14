package com.denis.shaormafinder.screens.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denis.shaormafinder.R
import com.denis.shaormafinder.auth.ReviewsRepository
import com.denis.shaormafinder.domain.Reviews
import kotlinx.coroutines.launch

/** O opțiune din meniul „⋮” al unei recenzii sau al unui răspuns. */
internal data class MenuItem(val label: String, val danger: Boolean = false, val onClick: () -> Unit)

internal val DangerRed = Color(0xFFE57373)

/** Butonul „⋮” cu opțiunile date; nu apare deloc dacă lista e goală. */
@Composable
internal fun ItemMenu(items: List<MenuItem>, enabled: Boolean) {
    if (items.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = "Mai multe", tint = Color.Gray)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = colorResource(R.color.black3)) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.label, color = if (item.danger) DangerRed else Color.White) },
                    onClick = { open = false; item.onClick() }
                )
            }
        }
    }
}

/** Fereastră de confirmare (ștergere, blocare). */
@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    busy: Boolean,
    gold: Color,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colorResource(R.color.black3),
        title = { Text(title, color = gold, fontSize = 20.sp) },
        text = { Text(text, color = Color.White) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) { Text(if (busy) "Așteaptă..." else confirm, color = DangerRed) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Anulează", color = Color.Gray) } }
    )
}

/** Raportarea unei recenzii sau a unui răspuns: alegi motivul, apoi „Trimite”. */
@Composable
internal fun ReportDialog(what: String, busy: Boolean, gold: Color, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colorResource(R.color.black3),
        title = { Text("Raportează $what", color = gold, fontSize = 20.sp) },
        text = {
            Column {
                Text("De ce nu e în regulă?", color = Color.Gray, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Reviews.REPORT_REASONS.forEach { r ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = reason == r, enabled = !busy, onClick = { reason = r })
                            .padding(vertical = 2.dp)
                    ) {
                        RadioButton(
                            selected = reason == r,
                            onClick = { reason = r },
                            enabled = !busy,
                            colors = RadioButtonDefaults.colors(selectedColor = gold, unselectedColor = Color.Gray)
                        )
                        Text(r, color = Color.White, fontSize = 14.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Raportul ajunge la moderator. Autorul nu află cine l-a trimis.", color = Color.Gray, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = { reason?.let(onSend) }, enabled = reason != null && !busy) {
                Text(if (busy) "Se trimite..." else "Trimite", color = if (reason != null) gold else Color.Gray)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Anulează", color = Color.Gray) } }
    )
}

/** Adminul: blochează sau deblochează contul cuiva (nu mai poate scrie nimic). Citește întâi starea. */
@Composable
internal fun BanDialog(uid: String, name: String, gold: Color, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var banned by remember(uid) { mutableStateOf<Boolean?>(null) }
    var failed by remember(uid) { mutableStateOf(false) }
    var busy by remember(uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(uid) {
        banned = ReviewsRepository.isBanned(uid)
        failed = banned == null
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colorResource(R.color.black3),
        title = { Text("Contul lui $name", color = gold, fontSize = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            when {
                failed -> Text("Nu am putut citi starea contului.", color = Color.White)
                banned == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = gold, modifier = Modifier.size(24.dp))
                }
                banned == true -> Text("Contul e blocat: nu mai poate scrie recenzii, răspunsuri sau rapoarte. Ce a scris rămâne până îl ștergi.", color = Color.White)
                else -> Text("Contul nu e blocat. Dacă îl blochezi, nu mai poate scrie recenzii, răspunsuri sau rapoarte.", color = Color.White)
            }
        },
        confirmButton = {
            val now = banned
            if (now != null) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val ok = ReviewsRepository.setBanned(uid, !now)
                            busy = false
                            onDone(
                                when {
                                    !ok -> "Nu am putut salva. Verifică internetul."
                                    now -> "Contul lui $name a fost deblocat."
                                    else -> "Contul lui $name a fost blocat."
                                }
                            )
                        }
                    }
                ) { Text(if (busy) "Așteaptă..." else if (now) "Deblochează" else "Blochează", color = if (now) gold else DangerRed) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Închide", color = Color.Gray) } }
    )
}
