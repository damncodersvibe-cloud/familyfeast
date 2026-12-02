package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ImageProcessor
import com.example.core.RecipeEngine
import com.example.data.model.Recipe
import com.example.data.model.RecipeStatus
import com.example.ui.theme.FamilyFeastThemeTokens
import com.example.ui.theme.InkTextLight

fun categoryEmoji(category: String): String = when (category.lowercase()) {
    "breakfast" -> "🥞"
    "lunch" -> "🥗"
    "dinner" -> "🍛"
    "dessert" -> "🍰"
    "snacks" -> "🥨"
    "festive" -> "🪔"
    "drinks" -> "🧋"
    "sides" -> "🥖"
    else -> "🍲"
}

@Composable
fun RecipePhotoBox(
    dataUri: String,
    contentDescription: String,
    category: String,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    val imageBitmap = remember(dataUri) {
        if (dataUri.isBlank()) null
        else ImageProcessor.decodeDataUriToBitmap(dataUri)?.asImageBitmap()
    }

    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        extended.lavenderCard.copy(alpha = 0.85f),
                        extended.honeyCard.copy(alpha = 0.9f),
                    )
                )
            ),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = categoryEmoji(category), fontSize = 34.sp)
                if (category.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTextLight.copy(alpha = 0.72f),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
fun RecipeGridCard(
    recipe: Recipe,
    isFavorited: Boolean,
    accentIndex: Int,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    val cardTone = when (accentIndex % 3) {
        0 -> extended.lavenderCard
        1 -> extended.limeCard
        else -> extended.honeyCard
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = cardTone,
        contentColor = InkTextLight,
        modifier = modifier
            .fillMaxWidth()
            .testTag("recipe_card_${recipe.id}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(18.dp)),
            ) {
                RecipePhotoBox(
                    dataUri = recipe.coverImageData,
                    contentDescription = "${recipe.title} photograph",
                    category = recipe.mealCategory,
                    modifier = Modifier.fillMaxSize(),
                )
                if (recipe.parsedStatus() == RecipeStatus.DRAFT) {
                    Surface(
                        color = Color(0xFF141218).copy(alpha = 0.86f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = "DRAFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.limeAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF141218).copy(alpha = 0.68f))
                        .testTag("fav_toggle_${recipe.id}"),
                ) {
                    Icon(
                        imageVector = if (isFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorited) "Remove from favourites" else "Add to favourites",
                        tint = if (isFavorited) MaterialTheme.colorScheme.primary else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                // Floating dark-glass time pill anchored cleanly at bottom-start
                Surface(
                    color = Color(0xFF141218).copy(alpha = 0.78f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${recipe.totalMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 14.dp),
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkTextLight,
                    fontWeight = FontWeight.SemiBold,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val metaText = listOf(recipe.cuisine, recipe.difficulty)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                    text = metaText.ifBlank { recipe.mealCategory.ifBlank { "Family Dish" } },
                    style = MaterialTheme.typography.labelSmall,
                    color = InkTextLight.copy(alpha = 0.74f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                if (recipe.contributorName.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "By ${recipe.contributorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTextLight.copy(alpha = 0.65f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun RecipeListCard(
    recipe: Recipe,
    isFavorited: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = FamilyFeastThemeTokens.extended
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recipe_list_card_${recipe.id}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            RecipePhotoBox(
                dataUri = recipe.coverImageData,
                contentDescription = "${recipe.title} photograph",
                category = recipe.mealCategory,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = recipe.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (recipe.parsedStatus() == RecipeStatus.DRAFT) {
                        Surface(
                            color = extended.limeAccent,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "DRAFT",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.onLimeAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                if (recipe.shortDescription.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = recipe.shortDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${recipe.totalMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restaurant,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${RecipeEngine.formatCulinaryQuantity(recipe.servings)} serv • ${recipe.difficulty}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (recipe.contributorName.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "By ${recipe.contributorName}${if (recipe.cuisine.isNotBlank()) " • ${recipe.cuisine}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("fav_list_toggle_${recipe.id}"),
            ) {
                Icon(
                    imageVector = if (isFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorited) "Remove from favourites" else "Add to favourites",
                    tint = if (isFavorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun CompactRecipePillCard(
    recipe: Recipe,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.width(176.dp),
    ) {
        Column {
            RecipePhotoBox(
                dataUri = recipe.coverImageData,
                contentDescription = "${recipe.title} photograph",
                category = recipe.mealCategory,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(98.dp)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${recipe.totalMinutes}m • ${recipe.mealCategory.ifBlank { recipe.difficulty }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
