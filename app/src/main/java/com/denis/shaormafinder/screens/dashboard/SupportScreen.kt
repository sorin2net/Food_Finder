package com.denis.shaormafinder.screens.dashboard

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denis.shaormafinder.R
import android.widget.Toast
import com.denis.shaormafinder.domain.Xp
import com.denis.shaormafinder.utils.Feedback
import com.denis.shaormafinder.utils.RewardedAds
import com.denis.shaormafinder.viewModel.DashboardViewModel

data class FAQItem(
    val question: String,
    val answer: String
)

data class ContactOption(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val action: () -> Unit
)

data class QuickAction(
    val title: String,
    val icon: ImageVector,
    val action: () -> Unit
)

/** Documentele publice ale aplicației (Firebase Hosting). */
const val PRIVACY_URL = "https://shaorma-finder.web.app/confidentialitate.html"
const val TERMS_URL = "https://shaorma-finder.web.app/termeni.html"

@Composable
fun SupportScreen(viewModel: DashboardViewModel) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var adLoading by remember { mutableStateOf(false) }
    var adsLeft by remember { mutableStateOf(viewModel.adsLeftToday()) }

    val faqList = remember {
        listOf(
            FAQItem("Cum aleg orașul?", "Apasă butonul cu orașul de pe ecranul principal."),
            FAQItem("De ce nu văd nicio shaormerie?", "Alege orașul din ecranul principal. Prima descărcare are nevoie de internet."),
            FAQItem("Funcționează aplicația fără internet?", "Da, pentru orașele descărcate deja."),
            FAQItem("De unde sunt informațiile despre localuri?", "Din surse publice: Google Maps, Wolt, Glovo, Bolt Food și site-urile localurilor. Prețul e cel mai mic găsit pentru o shaorma simplă."),
            FAQItem("Am găsit o informație greșită.", "Deschide localul și apasă „Raportează”, jos în pagină."),
            FAQItem("Știu o shaormerie care lipsește.", "Apasă „Lipsește o shaormerie?” mai sus și scrie-ne numele și adresa."),
            FAQItem("Cum las o recenzie?", "Deschide localul și apasă „Scrie o recenzie”."),
            FAQItem("Cum alege roata indecisului?", "La întâmplare, dintre localurile deschise acum din apropiere."),
            FAQItem("Cum văd doar localurile deschise acum?", "Intră într-o categorie și apasă „Deschise acum”."),
            FAQItem("Cum funcționează XP-ul și rangurile?", "Lista e în Profil, la „Cum câștigi XP”."),
            FAQItem("Ce este „Ajută-mă gratuit”?", "Vezi o reclamă scurtă și primești XP. Banii ajută la întreținerea aplicației."),
            FAQItem("Pot vedea traseul până la o shaormerie?", "Da: deschide localul și apasă „Navighează”."),
            FAQItem("Ce fac dacă locația nu funcționează?", "Activează locația pentru aplicație din Setările telefonului."),
            FAQItem("Sunt datele mele în siguranță?", "Locația exactă rămâne pe telefon. Cu cont, numele, poza, orașul și XP-ul apar în clasament. Detalii în Politica de confidențialitate.")
        )
    }

    val helpOptions = listOfNotNull(
        ContactOption(
            title = "Lipsește o shaormerie?",
            subtitle = "Spune-ne numele și adresa, o adăugăm",
            icon = Icons.Default.AddLocationAlt,
            action = { Feedback.reportMissingStore(context, viewModel.activeCity) }
        ),
        ContactOption(
            title = "Informație greșită?",
            subtitle = "Preț, program, poză sau local închis",
            icon = Icons.Default.Flag,
            action = {
                Toast.makeText(context, "Poți raporta și din pagina localului.", Toast.LENGTH_LONG).show()
                Feedback.contact(context)
            }
        )
    )

    val supportOptions = listOfNotNull(
        if (RewardedAds.isConfigured && activity != null) ContactOption(
            title = if (adLoading) "Se încarcă reclama..." else "Ajută-mă gratuit",
            subtitle = if (adsLeft > 0) "+${Xp.Source.REWARDED_AD.points} XP pe reclamă (mai ai $adsLeft azi)"
            else "Ai luat tot XP-ul de azi. Mulțumesc!",
            icon = Icons.Default.VolunteerActivism,
            action = {
                if (!adLoading) {
                    adLoading = true
                    RewardedAds.show(activity) { result ->
                        adLoading = false
                        when (result) {
                            RewardedAds.Result.Rewarded -> {
                                val xp = viewModel.onAdRewarded()
                                adsLeft = viewModel.adsLeftToday()
                                val text = if (xp > 0) "Mulțumesc! +$xp XP" else "Mulțumesc pentru ajutor!"
                                Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                            }
                            RewardedAds.Result.Closed ->
                                Toast.makeText(context, "Reclama a fost închisă înainte de final, fără XP.", Toast.LENGTH_SHORT).show()
                            is RewardedAds.Result.Failed ->
                                Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        ) else null,
        ContactOption(
            title = "Susține-mă",
            subtitle = "Doar dacă vrei să îmi susții munca direct",
            icon = Icons.Default.Language,
            action = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://revolut.me/teoremareziduri"))) }
            }
        )
    )

    val contactOptions = listOf(
        ContactOption(
            title = "Contact Email",
            subtitle = Feedback.EMAIL,
            icon = Icons.Default.Email,
            action = { Feedback.contact(context) }
        ),
        ContactOption(
            title = "Messenger",
            subtitle = "Mesaj Direct",
            icon = Icons.Default.Chat,
            action = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://m.me/denis.dumitriu.1"))) }
                    .onFailure {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.facebook.com/denis.dumitriu.1"))) }
                    }
            }
        )
    )

    val quickActions = listOfNotNull(
        QuickAction(
            title = "Evaluează aplicația",
            icon = Icons.Default.Star,
            action = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))) }
                    .onFailure {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"))) }
                    }
            }
        ),
        QuickAction(
            title = "Distribuie prietenilor",
            icon = Icons.Default.Share,
            action = {
                val shareIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Încearcă aplicația Shaorma Finder! https://play.google.com/store/apps/details?id=${context.packageName}")
                }
                context.startActivity(Intent.createChooser(shareIntent, "Distribuie prin"))
            }
        ),
        if (activity != null && RewardedAds.isConfigured && RewardedAds.privacyOptionsRequired(activity)) QuickAction(
            title = "Confidențialitate reclame",
            icon = Icons.Default.PrivacyTip,
            action = { RewardedAds.showPrivacyOptions(activity) }
        ) else null
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.black2))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.SupportAgent,
                    contentDescription = "Suport",
                    tint = colorResource(R.color.gold),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Nevoie de ajutor?",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorResource(R.color.gold)
                )
                Text(
                    text = "Sunt aici să te ajut",
                    fontSize = 16.sp,
                    color = Color.Gray
                )
            }
        }

        item { SectionTitle("Ajută-ne cu informațiile", top = 8.dp) }
        items(helpOptions) { option -> ContactCard(option) }

        item { SectionTitle("Susține aplicația") }
        items(supportOptions) { option -> ContactCard(option) }

        item { SectionTitle("Contact") }
        items(contactOptions) { option -> ContactCard(option) }

        item { SectionTitle("Acțiuni") }
        items(quickActions) { action -> QuickActionCard(action) }

        item { SectionTitle("Întrebări frecvente") }
        items(faqList) { faq -> FAQCard(faq) }

        item {
            AppInfoSection()
        }

        item {
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String, top: androidx.compose.ui.unit.Dp = 16.dp) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = colorResource(R.color.gold),
        modifier = Modifier.padding(top = top)
    )
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun ContactCard(option: ContactOption) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { option.action() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorResource(R.color.black3)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = option.icon,
                contentDescription = option.title,
                tint = colorResource(R.color.gold),
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = option.subtitle,
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Deschide",
                tint = Color.Gray
            )
        }
    }
}

@Composable
fun QuickActionCard(action: QuickAction) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { action.action() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorResource(R.color.black3)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.title,
                tint = colorResource(R.color.gold),
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = action.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Mergi",
                tint = Color.Gray
            )
        }
    }
}

@Composable
fun FAQCard(faq: FAQItem) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorResource(R.color.black3)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = faq.question,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Restrânge" else "Extinde",
                    tint = colorResource(R.color.gold)
                )
            }

            if (expanded) {
                Spacer(Modifier.height(12.dp))
                Divider(color = Color.Gray.copy(alpha = 0.3f))
                Spacer(Modifier.height(12.dp))
                Text(
                    text = faq.answer,
                    fontSize = 14.sp,
                    color = Color.Gray,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
fun AppInfoSection() {
    val context = LocalContext.current
    val packageInfo = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (e: Exception) {
            null
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorResource(R.color.black3)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Shaorma Finder",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colorResource(R.color.gold)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Versiunea ${packageInfo?.versionName ?: "1.0"}",
                fontSize = 14.sp,
                color = Color.Gray
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "© ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} Shaorma Finder. Toate drepturile rezervate.",
                fontSize = 12.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Design Grafic (Icon & Banner): Catrinescu Andreea",
                fontSize = 13.sp,
                color = colorResource(R.color.gold),
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TextButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))
                        context.startActivity(intent)
                    }
                ) {
                    Text("Confidențialitate", color = colorResource(R.color.gold), fontSize = 12.sp)
                }
                TextButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(TERMS_URL))
                        context.startActivity(intent)
                    }
                ) {
                    Text("Termeni și condiții", color = colorResource(R.color.gold), fontSize = 12.sp)
                }
            }
        }
    }
}