package com.denis.shaormafinder.screens.results

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.denis.shaormafinder.R
import com.denis.shaormafinder.domain.StoreModel
import com.denis.shaormafinder.screens.common.OpenStatusBadge
import com.denis.shaormafinder.screens.common.formatDistance

@Composable
fun ItemsPopular(
    item: StoreModel,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    onClick: () -> Unit,
    /** true în grilele cu 2 coloane: cardul umple celula. Altfel are lățime fixă (lista orizontală). */
    fillCell: Boolean = false
) {
    Column(
        modifier = Modifier
            .padding(vertical = 8.dp)
            // Lățime fixă (poza + margini): un nume lung se taie cu "...", nu mai lărgește cardul.
            .then(if (fillCell) Modifier.fillMaxWidth() else Modifier.width(151.dp))
            .background(
                colorResource(R.color.black3),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(8.dp)
            .clickable { onClick() }
    ) {

        Box(modifier = if (fillCell) Modifier.fillMaxWidth().aspectRatio(1.5f) else Modifier.size(135.dp, 90.dp)) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(item.ImagePath)
                    .crossfade(true)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build(),
                contentDescription = "Fotografie cu ${item.Title}",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        colorResource(R.color.grey),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentScale = ContentScale.Crop
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(colorResource(R.color.black3).copy(alpha = 0.75f))
                    .clickable(onClick = onFavoriteClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "Elimină de la favorite" else "Adaugă la favorite",
                    tint = colorResource(R.color.gold),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = item.Title,
            color = colorResource(R.color.white),
            modifier = Modifier.padding(top = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )

        Row(
            modifier = Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(R.drawable.location),
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = item.ShortAddress,
                color = colorResource(R.color.white),
                maxLines = 1,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp),
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp
            )
        }

        OpenStatusBadge(store = item, modifier = Modifier.padding(top = 4.dp))
        com.denis.shaormafinder.screens.common.PriceLine(
            store = item,
            compact = true,
            modifier = Modifier.padding(top = 2.dp)
        )

        if (item.distanceToUser > 0) {
            Text(
                text = formatDistance(item.distanceToUser),
                color = colorResource(R.color.gold),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun PopularSection(
    list: SnapshotStateList<StoreModel>,
    showPopularLoading: Boolean,
    categoryName: String,
    onStoreClick: (StoreModel) -> Unit,
    onSeeAllClick: () -> Unit,
    isStoreFavorite: (StoreModel) -> Boolean,
    onFavoriteToggle: (StoreModel) -> Unit
) {
    Column {
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp)
        ) {
            Text(
                text = "$categoryName populare",
                color = colorResource(R.color.gold),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Vezi toate",
                color = Color.White,
                fontSize = 16.sp,
                style = TextStyle(textDecoration = TextDecoration.Underline),
                modifier = Modifier.clickable { onSeeAllClick() }
            )
        }
        if (showPopularLoading) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp)
            ) {
                items(
                    items = list,
                    key = { it.getUniqueId() }
                ) { item ->
                    ItemsPopular(
                        item = item,
                        isFavorite = isStoreFavorite(item),
                        onFavoriteClick = { onFavoriteToggle(item) },
                        onClick = { onStoreClick(item) }
                    )
                }
            }
        }
    }
}

