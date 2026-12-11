package com.denis.shaormafinder.screens.dashboard

import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.SignalWifiOff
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
import com.denis.shaormafinder.R
import com.denis.shaormafinder.viewModel.DashboardViewModel
import com.denis.shaormafinder.utils.InterstitialAds
import java.io.File

@Composable
fun ProfileScreen(viewModel: DashboardViewModel) {
    val context = LocalContext.current

    var showEditDialog by remember { mutableStateOf(false) }

    var tempName by remember { mutableStateOf("") }

    val isSystemOnline by rememberConnectivityState()
    val account by com.denis.shaormafinder.auth.AccountManager.user.collectAsState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.updateUserImage(uri)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        if (granted) {
            viewModel.checkLocationPermission()
            Toast.makeText(context, "Locație activată!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Este necesară permisiunea pentru locale apropiate.", Toast.LENGTH_SHORT).show()
        }
    }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.black2)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = 40.dp, bottom = 24.dp)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Profilul meu",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.gold),
                modifier = Modifier.padding(bottom = 32.dp)
            )

            Box(
                modifier = Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(Color.Gray)
                    .clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
            ) {
                if (viewModel.userImagePath.value != null) {
                    AsyncImage(
                        model = File(viewModel.userImagePath.value!!),
                        contentDescription = "Poza de profil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (account?.photoUrl != null) {
                    // Fără poză aleasă în aplicație: folosim poza contului Google.
                    AsyncImage(
                        model = account?.photoUrl.toString(),
                        contentDescription = "Poza contului Google",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.profile),
                        contentDescription = "Profil implicit",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Icon(
                    painter = painterResource(android.R.drawable.ic_menu_camera),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Spațiu egal cu butonul de editare din dreapta, ca numele să fie centrat exact.
                Spacer(modifier = Modifier.width(48.dp))
                Text(
                    text = viewModel.userName.value,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false)
                )
                IconButton(onClick = {
                    tempName = viewModel.userName.value
                    showEditDialog = true
                }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editați numele",
                        tint = colorResource(R.color.gold)
                    )
                }
            }

            Text(
                text = viewModel.getUserRank(),
                fontSize = 18.sp,
                color = colorResource(R.color.gold),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                colors = CardDefaults.cardColors(containerColor = colorResource(R.color.black3)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Progres Rang", color = Color.White, fontSize = 14.sp)
                        Text("${viewModel.userPoints.value} XP", color = colorResource(R.color.gold), fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = viewModel.getRankProgress(),
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                        color = colorResource(R.color.gold),
                        trackColor = Color.DarkGray
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = viewModel.nextRankText() ?: "Ai ajuns la rangul maxim!",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                    XpHowTo()
                }
            }

            if (InterstitialAds.isConfigured) {
                Spacer(modifier = Modifier.height(16.dp))
                InAppAdsSwitch()
            }

            Spacer(modifier = Modifier.height(16.dp))
            AccountCard(viewModel)

            Spacer(modifier = Modifier.height(16.dp))
            LeaderboardCard(viewModel)

            Spacer(modifier = Modifier.height(16.dp))

            if (!isSystemOnline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .background(colorResource(R.color.black3), RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.SignalWifiOff,
                        contentDescription = null,
                        tint = Color.Red,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Fără internet – vezi datele salvate pe telefon",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (!viewModel.isLocationPermissionGranted.value) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .background(
                            color = colorResource(R.color.black3),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color.Red,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.padding(start = 16.dp)) {
                            Text(
                                text = "Activați locația GPS",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Necesar pentru localurile din apropiere",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                Text(
                    text = "Butonul nu funcționează? Deschide Setările",
                    color = colorResource(R.color.gold),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clickable {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        }
                )

            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .background(colorResource(R.color.black3), RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color.Green,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Locație activă",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                }
            }

        }

        if (showEditDialog) {
            AlertDialog(
                onDismissRequest = { showEditDialog = false },
                containerColor = colorResource(R.color.black3),
                title = { Text("Schimbă numele", color = colorResource(R.color.gold)) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = tempName,
                            onValueChange = { newValue ->
                                if (newValue.length <= 20) {
                                    tempName = newValue
                                }
                            },
                            singleLine = true,
                            label = { Text("Nume (max 20 caractere)") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = colorResource(R.color.gold),
                                unfocusedBorderColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "${tempName.length} / 20",
                            color = if (tempName.length >= 20) Color.Red else Color.Gray,
                            fontSize = 12.sp,
                            modifier = Modifier.align(Alignment.End).padding(top = 4.dp)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (tempName.isNotBlank()) {
                                viewModel.updateUserName(tempName)
                                showEditDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(R.color.gold))
                    ) {
                        Text("Salvează", color = Color.Black)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEditDialog = false }) {
                        Text("Anulează", color = Color.White)
                    }
                }
            )
        }
    }
}


@Composable
fun rememberConnectivityState(): State<Boolean> {
    val context = LocalContext.current
    val connectivityManager = remember {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    fun isConnected(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    val isOnline = remember { mutableStateOf(isConnected()) }

    DisposableEffect(connectivityManager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline.value = true
            }

            override fun onLost(network: Network) {
                isOnline.value = false
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(request, callback)

        onDispose {
            connectivityManager.unregisterNetworkCallback(callback)
        }
    }

    return isOnline
}
/** "Cum câștigi XP": lista surselor, ascunsă până o deschide utilizatorul. */
@Composable
private fun XpHowTo() {
    var open by remember { mutableStateOf(false) }
    val gold = colorResource(R.color.gold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { open = !open }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Cum câștigi XP", color = gold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(
            imageVector = if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = gold
        )
    }
    if (open) {
        com.denis.shaormafinder.domain.Xp.Source.entries.forEach { source ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text("+${source.points} XP", color = gold, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(62.dp))
                Text(source.label, color = Color.White, fontSize = 13.sp)
            }
        }
        // Rangurile nu se afișează: fiecare rang nou e o surpriză.
        Text("Unele au o limită pe zi.", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Comutatorul pentru reclamele din timpul folosirii. Oprit implicit; pornit = cel mult una la 10 minute. */
@Composable
private fun InAppAdsSwitch() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivityForAds() }
    var enabled by remember { mutableStateOf(InterstitialAds.isEnabled(context)) }
    var busy by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.black3)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Reclame în aplicație", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    text = if (enabled) "Pornite: rar, cel mult una la 10 minute. Mulțumesc!"
                    else "Oprite: nu vezi nicio reclamă. Pornește-le dacă vrei să susții aplicația.",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = enabled,
                enabled = !busy && activity != null,
                onCheckedChange = { wanted ->
                    val act = activity ?: return@Switch
                    busy = true
                    InterstitialAds.setEnabled(act, wanted) { final, message ->
                        enabled = final
                        busy = false
                        message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = colorResource(R.color.gold)
                )
            )
        }
    }
}

private tailrec fun Context.findActivityForAds(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivityForAds()
    else -> null
}

/** Contul Google: conectare, deconectare, ștergere. Necesar doar pentru recenzii și clasament. */
@Composable
private fun AccountCard(viewModel: DashboardViewModel) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivityForAds() }
    val scope = rememberCoroutineScope()
    val user by com.denis.shaormafinder.auth.AccountManager.user.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val gold = colorResource(R.color.gold)

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.black3)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Cont", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            if (user == null) {
                Text(
                    "Conectează-te ca să-ți păstrezi XP-ul pe orice telefon și să apari în clasament. Aplicația merge și fără cont.",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val act = activity ?: return@Button
                        busy = true
                        scope.launch {
                            when (val result = com.denis.shaormafinder.auth.AccountManager.signIn(act)) {
                                is com.denis.shaormafinder.auth.AccountManager.Result.Success -> {
                                    // Numele implicit e înlocuit cu numele contului Google; un nume ales rămâne.
                                    val googleName = result.user.displayName.orEmpty().trim()
                                    if (viewModel.userName.value == "Utilizatorule" && googleName.isNotEmpty()) {
                                        viewModel.updateUserName(googleName)
                                    }
                                    viewModel.syncCloudProfile(force = true)
                                    Toast.makeText(context, "Te-ai conectat!", Toast.LENGTH_SHORT).show()
                                }
                                is com.denis.shaormafinder.auth.AccountManager.Result.Failed ->
                                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                                else -> Unit
                            }
                            busy = false
                        }
                    },
                    enabled = !busy && activity != null,
                    colors = ButtonDefaults.buttonColors(containerColor = gold, contentColor = Color.Black),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (busy) "Se conectează..." else "Conectează-te cu Google", fontWeight = FontWeight.Bold)
                }
            } else {
                Text("Conectat ca ${user?.email.orEmpty()}", color = Color.Gray, fontSize = 13.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val act = activity ?: return@OutlinedButton
                            scope.launch { com.denis.shaormafinder.auth.AccountManager.signOut(act) }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Deconectează-te", color = gold, maxLines = 1) }
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Șterge contul", color = Color(0xFFE57373), maxLines = 1) }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colorResource(R.color.black3),
            title = { Text("Ștergi contul?", color = gold) },
            text = {
                Text(
                    "Contul tău din Shaorma Finder se șterge definitiv. Favoritele și XP-ul de pe telefon rămân.",
                    color = Color.White
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        val act = activity ?: return@Button
                        busy = true
                        scope.launch {
                            val ok = com.denis.shaormafinder.auth.AccountManager.deleteAccount(act)
                            Toast.makeText(
                                context,
                                if (ok) "Contul a fost șters." else "Nu am putut șterge contul. Încearcă din nou.",
                                Toast.LENGTH_LONG
                            ).show()
                            busy = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE57373))
                ) { Text("Șterge", color = Color.Black) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Anulează", color = Color.White) }
            }
        )
    }
}

/** Clasamentul după XP: „Orașul meu” (implicit) și „Toată țara”. Se citește doar când e afișat. */
@Composable
private fun LeaderboardCard(viewModel: DashboardViewModel) {
    val gold = colorResource(R.color.gold)
    val me by com.denis.shaormafinder.auth.AccountManager.user.collectAsState()
    val city = viewModel.activeCity
    var countryWide by rememberSaveable { mutableStateOf(city == null) }
    var entries by remember { mutableStateOf<List<com.denis.shaormafinder.domain.LeaderEntry>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = if (countryWide || city == null) null else city

    LaunchedEffect(scope, me?.uid, reload) {
        entries = null
        failed = false
        val result = com.denis.shaormafinder.auth.LeaderboardRepository.load(scope)
        if (result == null) failed = true else entries = result
    }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = colorResource(R.color.black3)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Clasament", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LeaderTab(if (city != null) "Orașul meu" else "Orașul meu", selected = !countryWide && city != null, enabled = city != null) {
                    countryWide = false; expanded = false
                }
                LeaderTab("Toată țara", selected = countryWide || city == null, enabled = true) {
                    countryWide = true; expanded = false
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            val list = entries
            when {
                failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("Nu am putut încărca clasamentul.", color = Color.Gray, fontSize = 13.sp)
                    TextButton(onClick = { reload++ }) { Text("Reîncearcă", color = gold) }
                }
                list == null -> Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = gold, modifier = Modifier.size(28.dp))
                }
                list.isEmpty() -> Text(
                    if (scope != null) "Încă nu e nimeni din ${scope} în clasament. Fii primul!" else "Încă nu e nimeni în clasament. Fii primul!",
                    color = Color.Gray, fontSize = 13.sp
                )
                else -> {
                    val shown = if (expanded) list else list.take(10)
                    shown.forEachIndexed { index, entry ->
                        LeaderRow(
                            position = index + 1,
                            entry = entry,
                            isMe = entry.uid == me?.uid,
                            rank = com.denis.shaormafinder.domain.Leaderboard.visibleRank(entry.xp, viewModel.userPoints.value)
                        )
                    }
                    if (list.size > 10) {
                        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (expanded) "Arată mai puțin" else "Vezi toți (${list.size})", color = gold)
                        }
                    }
                }
            }

            val hint = when {
                me == null -> "Conectează-te ca să apari în clasament."
                list != null && list.isNotEmpty() && com.denis.shaormafinder.domain.Leaderboard.positionOf(me?.uid, list) == null ->
                    "Nu ești încă în primii ${com.denis.shaormafinder.domain.Leaderboard.SIZE}. Mai adună XP!"
                else -> null
            }
            if (hint != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(hint, color = Color.Gray, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LeaderTab(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val gold = colorResource(R.color.gold)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) gold else colorResource(R.color.black2))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = when { selected -> Color.Black; enabled -> gold; else -> Color.Gray },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LeaderRow(position: Int, entry: com.denis.shaormafinder.domain.LeaderEntry, isMe: Boolean, rank: String) {
    val gold = colorResource(R.color.gold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isMe) gold.copy(alpha = 0.15f) else Color.Transparent)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$position",
            color = if (position <= 3) gold else Color.Gray,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(28.dp)
        )
        Box(
            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Gray),
            contentAlignment = Alignment.Center
        ) {
            // Fără poză Google (sau până se încarcă): aceeași imagine implicită ca în profil.
            AsyncImage(
                model = entry.photoUrl?.takeIf { it.isNotBlank() } ?: R.drawable.profile,
                placeholder = painterResource(R.drawable.profile),
                error = painterResource(R.drawable.profile),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(
                if (isMe) "${entry.name} (tu)" else entry.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(rank, color = Color.Gray, fontSize = 12.sp, maxLines = 1)
        }
        Text("${entry.xp} XP", color = gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
