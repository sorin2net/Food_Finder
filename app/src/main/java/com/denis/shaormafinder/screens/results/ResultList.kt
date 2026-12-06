package com.denis.shaormafinder.screens.results

import android.location.Location
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denis.shaormafinder.R
import com.denis.shaormafinder.data.AppDatabase
import com.denis.shaormafinder.domain.OpeningHours
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.domain.StoreSort
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.clickable
import com.denis.shaormafinder.utils.normalizedForSearch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import com.denis.shaormafinder.repository.Resource
import com.denis.shaormafinder.repository.ResultsRepository
import com.denis.shaormafinder.screens.common.ErrorScreen
import kotlinx.coroutines.delay
import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
fun ResultList(
    id: String,
    title: String,
    onBackClick: () -> Unit,
    onStoreClick: (StoreModel) -> Unit,
    onSeeAllClick: (mode: String, sort: String) -> Unit,
    isStoreFavorite: (StoreModel) -> Boolean,
    onFavoriteToggle: (StoreModel) -> Unit,
    allGlobalStores: List<StoreModel> = emptyList(),
    userLocation: Location? = null,
    lastUpdateTick: Long = 0L
) {
    val context = LocalContext.current
    val repository = remember(context) {
        val database = AppDatabase.getDatabase(context)
        ResultsRepository(database.subCategoryDao())
    }

    var searchTextInput by remember { mutableStateOf("") }
    var searchText by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("") }
    var openNowOnly by rememberSaveable { mutableStateOf(false) }
    var sortName by rememberSaveable { mutableStateOf(StoreSort.DISTANCE.name) }
    val sort = StoreSort.fromName(sortName)
    var hasError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val filteredStores by remember(allGlobalStores, id, selectedTag, searchText, lastUpdateTick, openNowOnly, sortName) {
        derivedStateOf {
            val query = searchText.normalizedForSearch()
            try {
                allGlobalStores.filter {
                    it.CategoryIds.contains(id) &&
                            it.isValid() &&
                            (selectedTag.isEmpty() || it.hasTag(selectedTag)) &&
                            (query.isEmpty() || it.Title.normalizedForSearch().contains(query) ||
                                    it.Address.normalizedForSearch().contains(query)) &&
                            (!openNowOnly || OpeningHours.statusFor(it).let { s -> s != null && s != OpeningHours.Status.CLOSED })
                }.let { sort.sort(it) }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    val popularStores by remember(filteredStores) {
        derivedStateOf {
            filteredStores.filter { it.IsPopular }.take(6)
        }
    }

    val nearestStores by remember(filteredStores) {
        derivedStateOf {
            filteredStores.take(6)
        }
    }

    val popularSnapshot = remember(popularStores) { listToSnapshot(popularStores) }
    val nearestSnapshot = remember(nearestStores) { listToSnapshot(nearestStores) }


    LaunchedEffect(searchTextInput) {
        delay(300)
        searchText = searchTextInput
    }

    val subCategoryState by remember(id) {
        repository.loadSubCategory(id)
    }.observeAsState(Resource.Loading())

    val subCategoryList = when (subCategoryState) {
        is Resource.Success -> subCategoryState.data ?: emptyList()
        is Resource.Error -> {
            errorMessage = subCategoryState.message ?: "Eroare la categorii"
            hasError = true
            emptyList()
        }
        else -> emptyList()
    }
    val subCategorySnapshot = remember(subCategoryList) { listToSnapshot(subCategoryList) }



    if (hasError) {
        ErrorScreen(message = errorMessage, onRetry = { hasError = false })
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(color = colorResource(R.color.black2))
            .navigationBarsPadding()
    ) {
        item { TopTile(title, onBackClick) }

        item {
            Search(
                text = searchTextInput,
                onValueChange = { searchTextInput = it }
            )
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                OpenNowChip(selected = openNowOnly, onToggle = { openNowOnly = !openNowOnly })
                SortChip(current = sort, onSelect = { sortName = it.name })
            }
        }

        if (searchText.isNotEmpty()) {
            item {
                Text(
                    text = "Rezultatele căutării (${filteredStores.size})",
                    color = colorResource(R.color.gold),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (filteredStores.isEmpty()) {
                item { EmptyStateMessage("Nu am găsit niciun local care să conțină \"$searchText\".") }
            } else {
                items(
                    items = filteredStores.chunked(2),
                    key = { row -> row.joinToString("-") { it.getUniqueId() } }
                ) { rowItems ->
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        rowItems.forEach { store ->
                            Box(modifier = Modifier.weight(1f)) {
                                ItemsPopular(
                                    item = store,
                                    isFavorite = isStoreFavorite(store),
                                    onFavoriteClick = { onFavoriteToggle(store) },
                                    onClick = { onStoreClick(store) }
                                )
                            }
                        }
                        if (rowItems.size < 2) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        else {
            item {
                SubCategory(
                    subCategory = subCategorySnapshot,
                    showSubCategoryLoading = subCategoryState is Resource.Loading,
                    selectedCategoryName = selectedTag,
                    onCategoryClick = { selectedTag = if (selectedTag == it) "" else it }
                )
            }

            if (subCategoryState is Resource.Loading) {
                item { LoadingIndicator() }
            } else {
                if (popularStores.isEmpty() && nearestStores.isEmpty()) {
                    item {
                        EmptyStateMessage(
                            "Momentan nu am găsit locații${if (openNowOnly) " deschise acum" else ""} în categoria $title${if(selectedTag.isNotEmpty()) " pentru $selectedTag" else ""}."
                        )
                    }
                } else {
                    if (popularStores.isNotEmpty()) {
                        item {
                            PopularSection(
                                list = popularSnapshot,
                                showPopularLoading = false,
                                categoryName = title,
                                onStoreClick = onStoreClick,
                                onSeeAllClick = { onSeeAllClick("popular", sortName) },
                                isStoreFavorite = isStoreFavorite,
                                onFavoriteToggle = onFavoriteToggle
                            )
                        }
                    }

                    if (nearestStores.isNotEmpty()) {
                        item {
                            NearestList(
                                list = nearestSnapshot,
                                showNearestLoading = false,
                                categoryName = title,
                                onStoreClick = onStoreClick,
                                onSeeAllClick = { onSeeAllClick("nearest", sortName) },
                                title = when (sort) {
                                    StoreSort.DISTANCE -> "$title în apropiere"
                                    StoreSort.PRICE -> "$title după preț"
                                    StoreSort.RATING -> "$title după rating"
                                },
                                isStoreFavorite = isStoreFavorite,
                                onFavoriteToggle = onFavoriteToggle
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenNowChip(selected: Boolean, onToggle: () -> Unit) {
    val gold = colorResource(R.color.gold)
    FilterChip(
        selected = selected,
        onClick = onToggle,
        label = { Text("Deschise acum", fontWeight = FontWeight.SemiBold) },
        leadingIcon = {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.Schedule,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colorResource(R.color.black3),
            labelColor = Color.White,
            iconColor = gold,
            selectedContainerColor = gold,
            selectedLabelColor = Color.Black,
            selectedLeadingIconColor = Color.Black
        ),
        border = null,
    )
}

@Composable
private fun SortChip(current: StoreSort, onSelect: (StoreSort) -> Unit) {
    val gold = colorResource(R.color.gold)
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(colorResource(R.color.black3))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Default.SwapVert,
                contentDescription = null,
                tint = gold,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = " Sortează: ${current.label}",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colorResource(R.color.black3)
        ) {
            StoreSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.label,
                            color = if (option == current) gold else Color.White,
                            fontWeight = if (option == current) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = { onSelect(option); expanded = false }
                )
            }
        }
    }
}

@Composable
fun LoadingIndicator() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(4) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        color = colorResource(R.color.black3),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(95.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .shimmerEffect()
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(160.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .shimmerEffect()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .width(100.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .shimmerEffect()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .width(70.dp)
                            .height(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .shimmerEffect()
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateMessage(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 80.dp, start = 32.dp, end = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = androidx.compose.material.icons.Icons.Default.SearchOff,
            contentDescription = null,
            tint = Color.Gray,
            modifier = Modifier.size(64.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = message,
            color = Color.Gray,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 22.sp
        )
    }
}

fun <T> listToSnapshot(list: List<T>): SnapshotStateList<T> {
    val snapshot = mutableStateListOf<T>()
    snapshot.addAll(list)
    return snapshot
}

fun Modifier.shimmerEffect(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )

    val shimmerColors = listOf(
        Color.Gray.copy(alpha = 0.6f),
        Color.Gray.copy(alpha = 0.2f),
        Color.Gray.copy(alpha = 0.6f),
    )

    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = Offset.Zero,
        end = Offset(x = translateAnim.value, y = translateAnim.value)
    )
    this.background(brush)
}