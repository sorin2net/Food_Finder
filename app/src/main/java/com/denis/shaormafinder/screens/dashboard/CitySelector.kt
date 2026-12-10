package com.denis.shaormafinder.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denis.shaormafinder.R
import com.denis.shaormafinder.domain.Cities
import com.denis.shaormafinder.utils.normalizedForSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults

/** Butonul "📍 Iași ▾" de pe ecranul principal + dialogul de alegere a orașului. */
@Composable
fun CitySelector(
    selection: Cities.Selection,
    activeCity: String?,
    cities: List<Pair<String, Int>>,
    onSelect: (Cities.Selection) -> Unit,
    modifier: Modifier = Modifier,
    needsChoice: Boolean = false
) {
    var showDialog by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val gold = colorResource(R.color.gold)

    val label = when (selection) {
        Cities.Selection.NearMe -> if (needsChoice) "Alege orașul tău" else "Lângă mine · " + (activeCity ?: "se caută...")
        Cities.Selection.All -> "Toate orașele"
        is Cities.Selection.Specific -> selection.name
    }

    Row(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (needsChoice) gold.copy(alpha = 0.25f) else colorResource(R.color.black3))
            .clickable { showDialog = true }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.LocationOn, contentDescription = null, tint = gold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(Icons.Default.ArrowDropDown, contentDescription = "Alege orașul", tint = gold)
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false; query = "" },
            containerColor = colorResource(R.color.black3),
            title = { Text("Alege orașul", color = gold, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Căutare: apare doar când lista devine lungă (după extinderea națională).
                    if (cities.size > 6) {
                        item {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                placeholder = { Text("Caută orașul...", color = Color.Gray) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = gold) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = gold,
                                    unfocusedBorderColor = Color.Gray,
                                    cursorColor = gold
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            )
                        }
                    }
                    item {
                        CityOption(
                            icon = Icons.Default.MyLocation,
                            title = "Lângă mine",
                            subtitle = activeCity?.let { "Acum: $it" } ?: "Activează locația pentru detectare automată",
                            selected = selection == Cities.Selection.NearMe
                        ) { onSelect(Cities.Selection.NearMe); showDialog = false; query = "" }
                    }
                    item {
                        CityOption(
                            icon = Icons.Default.Public,
                            title = "Toate orașele",
                            subtitle = "${cities.sumOf { it.second }} localuri",
                            selected = selection == Cities.Selection.All
                        ) { onSelect(Cities.Selection.All); showDialog = false; query = "" }
                    }
                    val q = query.normalizedForSearch()
                    val shown = if (q.isEmpty()) cities else cities.filter { it.first.normalizedForSearch().contains(q) }
                    items(shown, key = { it.first }) { (name, count) ->
                        CityOption(
                            icon = Icons.Default.LocationOn,
                            title = name,
                            subtitle = if (count == 1) "1 local" else "$count localuri",
                            selected = selection == Cities.Selection.Specific(name)
                        ) { onSelect(Cities.Selection.Specific(name)); showDialog = false; query = "" }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false; query = "" }) { Text("Închide", color = Color.White) }
            }
        )
    }
}

@Composable
private fun CityOption(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val gold = colorResource(R.color.gold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) gold.copy(alpha = 0.15f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = gold, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.Gray, fontSize = 12.sp)
        }
        if (selected) Icon(Icons.Default.Check, contentDescription = "Selectat", tint = gold)
    }
}
