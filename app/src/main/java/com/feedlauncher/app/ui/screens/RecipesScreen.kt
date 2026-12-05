package com.feedlauncher.app.ui.screens

import com.feedlauncher.app.ui.theme.safeTopPadding
import com.feedlauncher.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.Recipe
import com.feedlauncher.app.ui.theme.LocalThemeMode

@Composable
fun RecipesScreen(
    recipes: List<Recipe>,
    isScraping: Boolean,
    scrapeError: String?,
    onScrapeUrl: (String) -> Unit,
    onClearError: () -> Unit,
    onOpenRecipe: (Recipe) -> Unit,
    onDeleteRecipe: (String) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.background
) {
    var urlInput by remember { mutableStateOf("") }
    var searchFilter by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    val isAmoled = LocalThemeMode.current == AppThemeMode.AMOLED
    val cardBorder = if (isAmoled) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null

    val filteredRecipes = remember(recipes, searchFilter) {
        val q = searchFilter.trim()
        if (q.isBlank()) recipes else recipes.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.domain.contains(q, ignoreCase = true) ||
                it.ingredients.any { ing -> ing.text.contains(q, ignoreCase = true) }
        }
    }

    ScrollableStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(340.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp
    ) {
        // Scraper input card
        item(span = StaggeredGridItemSpan.FullLine) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder,
                modifier = Modifier.wrapContentWidth(Alignment.Start).widthIn(max = 760.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Restaurant,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.recipes_scrape_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = stringResource(R.string.recipes_scrape_subtitle),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = {
                            urlInput = it
                            if (scrapeError != null) onClearError()
                        },
                        placeholder = { Text(stringResource(R.string.recipes_url_placeholder), fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            if (urlInput.isNotEmpty()) {
                                IconButton(onClick = {
                                    urlInput = ""
                                    onClearError()
                                }) {
                                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.common_clear))
                                }
                            } else {
                                IconButton(onClick = {
                                    val pasted = clipboardManager.getText()?.text.orEmpty().trim()
                                    if (pasted.isNotBlank()) {
                                        urlInput = pasted
                                        onClearError()
                                    }
                                }) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = stringResource(R.string.recipes_paste_clipboard))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!scrapeError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = scrapeError,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val target = urlInput.trim()
                            if (target.isNotBlank()) {
                                onScrapeUrl(target)
                                urlInput = ""
                            }
                        },
                        enabled = !isScraping && urlInput.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isScraping) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.recipes_scraping_progress))
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.recipes_scrape_button), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Saved recipes header + optional filter
        if (recipes.isNotEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.recipes_saved_header, recipes.size),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (recipes.size >= 4) {
                item {
                    OutlinedTextField(
                        value = searchFilter,
                        onValueChange = { searchFilter = it },
                        placeholder = { Text(stringResource(R.string.recipes_filter_placeholder), fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            if (searchFilter.isNotEmpty()) {
                                IconButton(onClick = { searchFilter = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.common_clear))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (filteredRecipes.isEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Restaurant,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (recipes.isEmpty()) stringResource(R.string.recipes_empty_title) else stringResource(R.string.recipes_no_results_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (recipes.isEmpty()) {
                                stringResource(R.string.recipes_empty_subtitle)
                            } else {
                                stringResource(R.string.recipes_no_results_subtitle)
                            },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredRecipes, key = { it.id }) { recipe ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .gamepadItem(
                            key = "recipe_" + recipe.id,
                            a = GamepadAction(R.string.pad_open) { onOpenRecipe(recipe) }
                        )
                        .clickable { onOpenRecipe(recipe) }
                ) {
                    Column {
                        if (!recipe.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = recipe.imageUrl,
                                contentDescription = recipe.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                        }

                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    if (recipe.domain.isNotBlank()) {
                                        Text(
                                            text = recipe.domain.uppercase(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                    }
                                    Text(
                                        text = recipe.title,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onDeleteRecipe(recipe.id) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = stringResource(R.string.recipes_delete_cd),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val ingCount = recipe.ingredients.count { !it.isSectionHeader }
                            val stepCount = recipe.steps.count { !it.isSectionHeader }
                            val metaLine = buildList {
                                if (ingCount > 0) add(stringResource(R.string.recipes_ingredients_count, ingCount))
                                if (stepCount > 0) add(stringResource(R.string.recipes_steps_count, stepCount))
                                val timeText = recipe.totalTime.ifBlank { recipe.prepTime }
                                if (timeText.isNotBlank()) add(timeText)
                                if (recipe.servings.isNotBlank()) add(recipe.servings)
                            }.joinToString(" · ")

                            if (metaLine.isNotBlank()) {
                                Text(
                                    text = metaLine,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecipeDetailScreen(
    recipe: Recipe,
    onBack: () -> Unit,
    onToggleIngredient: (Int) -> Unit,
    onClearChecked: () -> Unit,
    onShare: () -> Unit,
    onOpenOriginal: () -> Unit,
    onDelete: () -> Unit
) {
    val isAmoled = LocalThemeMode.current == AppThemeMode.AMOLED
    val cardBorder = if (isAmoled) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isAmoled) 0.dp else 2.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .safeTopPadding()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.recipe_detail_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            if (recipe.domain.isNotBlank()) {
                                Text(
                                    text = recipe.domain,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.share_recipe_chooser)
                            )
                        }
                        IconButton(onClick = onOpenOriginal) {
                            Icon(
                                imageVector = Icons.Filled.OpenInBrowser,
                                contentDescription = stringResource(R.string.common_open_in_browser)
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.recipes_delete_cd),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (isAmoled) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = if (isAmoled) 0.dp else 4.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onShare,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.common_share), fontSize = 13.sp)
                        }
                        Button(
                            onClick = onOpenOriginal,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.recipe_source_page), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val recipeScrollState = rememberScrollState()
        Box(modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(recipeScrollState)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = recipe.title,
                    fontSize = 23.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.ExtraBold
                )
    
                val metaBadges = buildList {
                    if (recipe.prepTime.isNotBlank()) add(Pair(Icons.Filled.AccessTime, stringResource(R.string.recipe_prep_time, recipe.prepTime)))
                    if (recipe.cookTime.isNotBlank()) add(Pair(Icons.Filled.AccessTime, stringResource(R.string.recipe_cook_time, recipe.cookTime)))
                    if (recipe.totalTime.isNotBlank() && recipe.totalTime != recipe.prepTime) {
                        add(Pair(Icons.Filled.AccessTime, stringResource(R.string.recipe_total_time, recipe.totalTime)))
                    }
                    if (recipe.servings.isNotBlank()) add(Pair(Icons.Filled.People, recipe.servings))
                }
    
                if (metaBadges.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        metaBadges.forEach { (icon, label) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
    
                if (!recipe.imageUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    AsyncImage(
                        model = recipe.imageUrl,
                        contentDescription = recipe.title,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
    
                if (recipe.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = recipe.description,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
    
                // Ingredients checklist card
                if (recipe.ingredients.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isAmoled) 0.55f else 0.45f)),
                        border = cardBorder
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.recipe_ingredients_title),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (recipe.checkedIngredients.isNotEmpty()) {
                                    TextButton(onClick = onClearChecked) {
                                        Text(stringResource(R.string.recipe_clear_checked), fontSize = 12.sp)
                                    }
                                }
                            }
    
                            Spacer(modifier = Modifier.height(6.dp))
    
                            recipe.ingredients.forEachIndexed { idx, ing ->
                                if (ing.isSectionHeader) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = ing.text,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                } else {
                                    val checked = recipe.checkedIngredients.contains(idx)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onToggleIngredient(idx) }
                                            .padding(vertical = 6.dp, horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                            contentDescription = null,
                                            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = ing.text,
                                            fontSize = 15.sp,
                                            lineHeight = 21.sp,
                                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (checked) {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
    
                // Preparation steps
                if (recipe.steps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = stringResource(R.string.recipe_steps_title),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
    
                    recipe.steps.forEach { step ->
                        if (step.isSectionHeader) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = step.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = step.number.toString(),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = step.text,
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.94f),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
    
                Spacer(modifier = Modifier.height(24.dp))
            }
            PlatformVerticalScrollbar(
                state = recipeScrollState,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp)
            )
        }
    }
}
