package com.feedlauncher.app.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import com.feedlauncher.app.ui.theme.RoundedCornerShape
import com.feedlauncher.app.ui.theme.windowColumns
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.feedlauncher.app.data.AppThemeMode
import com.feedlauncher.app.data.Article
import com.feedlauncher.app.data.SavedArticleEntry
import com.feedlauncher.app.data.BoardType
import com.feedlauncher.app.data.Recipe
import com.feedlauncher.app.data.SavedBoard
import com.feedlauncher.app.ui.theme.LocalThemeMode

private const val BOARD_FILTER_OVERVIEW = "__OVERVIEW__"
private const val BOARD_FILTER_UNSORTED = "__UNSORTED__"

@Composable
fun SavedBoardsScreen(
    boards: List<SavedBoard>,
    savedEntries: List<SavedArticleEntry>,
    selectedBoardFilter: String?,
    searchQuery: String,
    onSelectBoardFilter: (String?) -> Unit,
    onCreateBoard: (String, BoardType) -> Unit,
    onRenameBoard: (String, String) -> Unit,
    onDeleteBoard: (String) -> Unit,
    onOpenArticle: (Article) -> Unit,
    onEditArticleBoards: (Article) -> Unit,
    onRemoveSaved: (String) -> Unit,
    recipes: List<Recipe> = emptyList(),
    isScrapingRecipe: Boolean = false,
    recipeError: String? = null,
    onScrapeRecipe: (boardId: String, url: String) -> Unit = { _, _ -> },
    onClearRecipeError: () -> Unit = {},
    onOpenRecipe: (Recipe) -> Unit = {},
    onDeleteRecipe: (String) -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newBoardType by remember { mutableStateOf(BoardType.ARTICLES) }
    var boardToRename by remember { mutableStateOf<SavedBoard?>(null) }
    var boardToDelete by remember { mutableStateOf<SavedBoard?>(null) }

    val isAmoled = LocalThemeMode.current == AppThemeMode.AMOLED
    val cardBorder = if (isAmoled) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null

    val q = searchQuery.trim()
    val filteredEntries = remember(savedEntries, selectedBoardFilter, q) {
        val byBoard = when (selectedBoardFilter) {
            null, BOARD_FILTER_OVERVIEW -> savedEntries
            BOARD_FILTER_UNSORTED -> savedEntries.filter { it.boardIds.isEmpty() }
            else -> savedEntries.filter { it.boardIds.contains(selectedBoardFilter) }
        }
        if (q.isBlank()) {
            byBoard
        } else {
            byBoard.filter {
                it.article.title.contains(q, ignoreCase = true) ||
                    it.article.snippet.contains(q, ignoreCase = true) ||
                    it.article.sourceTitle.contains(q, ignoreCase = true)
            }
        }
    }

    val isOverviewMode = selectedBoardFilter == BOARD_FILTER_OVERVIEW && q.isBlank()
    val selectedBoard = boards.find { it.id == selectedBoardFilter }
    val boardColumns = windowColumns(minColumn = 230.dp).coerceAtLeast(2)
    val pinColumns = windowColumns(minColumn = 190.dp).coerceAtLeast(2)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor)
    ) {
        // Top Pinterest-style board filter bar + "+ Nowa tablica" button
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = selectedBoardFilter == null,
                        onClick = { onSelectBoardFilter(null) },
                        label = { Text(stringResource(R.string.boards_all_count, savedEntries.size)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }

                item {
                    FilterChip(
                        selected = selectedBoardFilter == BOARD_FILTER_OVERVIEW,
                        onClick = { onSelectBoardFilter(BOARD_FILTER_OVERVIEW) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Dashboard,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.boards_tab_count, boards.size)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }

                items(boards, key = { it.id }) { board ->
                    val count = if (board.type == BoardType.RECIPES) {
                        recipes.count { it.boardId == board.id }
                    } else {
                        savedEntries.count { it.boardIds.contains(board.id) }
                    }
                    FilterChip(
                        selected = selectedBoardFilter == board.id,
                        onClick = { onSelectBoardFilter(board.id) },
                        label = { Text("${board.name} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }

                val unsortedCount = savedEntries.count { it.boardIds.isEmpty() }
                if (unsortedCount > 0 && boards.isNotEmpty()) {
                    item {
                        FilterChip(
                            selected = selectedBoardFilter == BOARD_FILTER_UNSORTED,
                            onClick = { onSelectBoardFilter(BOARD_FILTER_UNSORTED) },
                            label = { Text(stringResource(R.string.boards_unsorted_count, unsortedCount)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.boards_new_button), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        if (selectedBoard?.type == BoardType.RECIPES) {
            // A recipe board: header with rename / delete, then the recipe importer + the recipes in this board
            val boardRecipes = recipes.filter { it.boardId == selectedBoard.id }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = cardBorder,
                modifier = Modifier
                    .widthIn(max = 784.dp)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = selectedBoard.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            text = stringResource(R.string.boards_recipes_count, boardRecipes.size),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { boardToRename = selectedBoard }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.boards_rename_title), modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { boardToDelete = selectedBoard }) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.boards_delete_title),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            RecipesScreen(
                recipes = boardRecipes,
                isScraping = isScrapingRecipe,
                scrapeError = recipeError,
                onScrapeUrl = { url -> onScrapeRecipe(selectedBoard.id, url) },
                onClearError = onClearRecipeError,
                onOpenRecipe = onOpenRecipe,
                onDeleteRecipe = onDeleteRecipe,
                containerColor = Color.Transparent
            )
        } else if (isOverviewMode) {
            // Pinterest-style 2-column Boards Grid with 3-image collage covers
            if (boards.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = cardBorder
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Dashboard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.boards_empty_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.boards_empty_subtitle),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.boards_create_first))
                            }
                        }
                    }
                }
            } else {
                ScrollableLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val rows = boards.chunked(boardColumns)
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowBoards ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowBoards.forEach { board ->
                                val boardItems = savedEntries.filter { it.boardIds.contains(board.id) }
                                val boardRecipes = recipes.filter { it.boardId == board.id }
                                BoardCollageCard(
                                    board = board,
                                    entries = boardItems,
                                    recipes = boardRecipes,
                                    cardBorder = cardBorder,
                                    onOpenBoard = { onSelectBoardFilter(board.id) },
                                    onRename = { boardToRename = board },
                                    onDelete = { boardToDelete = board },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(boardColumns - rowBoards.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = cardBorder
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (selectedBoardFilter != null) stringResource(R.string.boards_board_empty_title) else stringResource(R.string.boards_no_saved_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.boards_no_saved_subtitle),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            // Pinterest-style 2-column Staggered Masonry Grid of Pins
            val activeBoard = boards.find { it.id == selectedBoardFilter }
            ScrollableStaggeredGrid(
                columns = StaggeredGridCells.Fixed(pinColumns), // at least 2 columns, even on narrow phones
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 10.dp
            ) {
                if (activeBoard != null) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = cardBorder,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeBoard.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Text(
                                        text = stringResource(R.string.boards_items_count, filteredEntries.size),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { boardToRename = activeBoard }) {
                                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.boards_rename_title), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { boardToDelete = activeBoard }) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = stringResource(R.string.boards_delete_title),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                items(filteredEntries, key = { it.article.id }) { entry ->
                    PinterestPinCard(
                        entry = entry,
                        boards = boards,
                        cardBorder = cardBorder,
                        onOpenArticle = { onOpenArticle(entry.article) },
                        onEditBoards = { onEditArticleBoards(entry.article) },
                        onRemoveSaved = { onRemoveSaved(entry.article.id) }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        BoardNameDialog(
            title = stringResource(R.string.boards_new_button),
            initialValue = "",
            confirmLabel = stringResource(R.string.common_create),
            type = newBoardType,
            onTypeChange = { newBoardType = it },
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                onCreateBoard(name, newBoardType)
                showCreateDialog = false
            }
        )
    }

    boardToRename?.let { target ->
        BoardNameDialog(
            title = stringResource(R.string.boards_rename_title),
            initialValue = target.name,
            confirmLabel = stringResource(R.string.common_save),
            onDismiss = { boardToRename = null },
            onConfirm = { newName ->
                onRenameBoard(target.id, newName)
                boardToRename = null
            }
        )
    }

    boardToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { boardToDelete = null },
            title = { Text(stringResource(R.string.boards_delete_confirm_title, target.name)) },
            text = {
                Text(
                    stringResource(
                        if (target.type == BoardType.RECIPES) R.string.boards_delete_recipes_body else R.string.boards_delete_confirm_body
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    onDeleteBoard(target.id)
                    boardToDelete = null
                }) {
                    Text(stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { boardToDelete = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun BoardCollageCard(
    board: SavedBoard,
    entries: List<SavedArticleEntry>,
    recipes: List<Recipe>,
    cardBorder: BorderStroke?,
    onOpenBoard: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isRecipeBoard = board.type == BoardType.RECIPES
    val images = remember(entries, recipes, isRecipeBoard) {
        if (isRecipeBoard) {
            recipes.mapNotNull { it.imageUrl?.takeIf { u -> u.isNotBlank() } }.take(3)
        } else {
            entries.mapNotNull { it.article.imageUrl?.takeIf { u -> u.isNotBlank() } }.take(3)
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder,
        modifier = modifier
            .gamepadItem(key = "board_" + board.id, a = GamepadAction(R.string.pad_open, onOpenBoard))
            .clickable(onClick = onOpenBoard)
    ) {
        Column {
            // 3-tile Pinterest collage cover
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (images.isNotEmpty()) {
                        AsyncImage(
                            model = images[0],
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (isRecipeBoard) Icons.Filled.Restaurant else Icons.Filled.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (images.size >= 2) {
                            AsyncImage(
                                model = images[1],
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (images.size >= 3) {
                            AsyncImage(
                                model = images[2],
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = board.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isRecipeBoard) {
                            stringResource(R.string.boards_recipes_count, recipes.size)
                        } else {
                            stringResource(R.string.boards_pins_count, entries.size)
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.boards_options_cd),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.boards_rename_action)) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.boards_delete_title), color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinterestPinCard(
    entry: SavedArticleEntry,
    boards: List<SavedBoard>,
    cardBorder: BorderStroke?,
    onOpenArticle: () -> Unit,
    onEditBoards: () -> Unit,
    onRemoveSaved: () -> Unit
) {
    val article = entry.article
    val assignedBoardNames = remember(entry.boardIds, boards) {
        boards.filter { entry.boardIds.contains(it.id) }.map { it.name }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .gamepadItem(
                key = article.id,
                a = GamepadAction(R.string.pad_open, onOpenArticle),
                x = GamepadAction(R.string.pad_boards, onEditBoards),
                y = GamepadAction(R.string.pad_remove, onRemoveSaved)
            )
            .clickable(onClick = onOpenArticle)
    ) {
        Column {
            if (!article.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = article.sourceTitle.ifBlank { article.domain }.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = article.title,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )

                if (article.imageUrl.isNullOrBlank() && article.snippet.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = article.snippet,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (assignedBoardNames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = assignedBoardNames.joinToString(" · "),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onEditBoards,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = stringResource(R.string.boards_change_boards_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onRemoveSaved,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkRemove,
                            contentDescription = stringResource(R.string.boards_remove_saved),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToBoardSheet(
    article: Article,
    boards: List<SavedBoard>,
    savedEntries: List<SavedArticleEntry>,
    onDismiss: () -> Unit,
    onQuickSaveWithoutBoard: () -> Unit,
    onToggleBoard: (String) -> Unit,
    onCreateBoardAndAssign: (String) -> Unit,
    onRemoveSaved: () -> Unit
) {
    // Articles can only be pinned to article boards (recipe boards hold imported recipes).
    @Suppress("NAME_SHADOWING")
    val boards = boards.filter { it.type == BoardType.ARTICLES }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newBoardName by remember { mutableStateOf("") }
    val currentEntry = remember(article.id, savedEntries) {
        savedEntries.find { it.article.id == article.id }
    }
    val assignedBoards = currentEntry?.boardIds ?: emptySet()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.boards_save_sheet_title),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = article.title,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick create new board inline
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newBoardName,
                    onValueChange = { newBoardName = it },
                    placeholder = { Text(stringResource(R.string.boards_new_name_placeholder), fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val clean = newBoardName.trim()
                        if (clean.isNotBlank()) {
                            onCreateBoardAndAssign(clean)
                            newBoardName = ""
                        }
                    },
                    enabled = newBoardName.isNotBlank(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.common_create))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (boards.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.boards_your_boards_header),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                boards.forEach { board ->
                    val isChecked = assignedBoards.contains(board.id)
                    val count = savedEntries.count { it.boardIds.contains(board.id) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleBoard(board.id) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = board.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = stringResource(R.string.boards_pins_count, count),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (isChecked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                            contentDescription = null,
                            tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentEntry != null) {
                    OutlinedButton(
                        onClick = onRemoveSaved,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.BookmarkRemove,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.boards_remove_saved), fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                    }
                }

                Button(
                    onClick = {
                        if (currentEntry == null) {
                            onQuickSaveWithoutBoard()
                        } else {
                            onDismiss()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (currentEntry == null) stringResource(R.string.boards_save_without_board) else stringResource(R.string.common_done),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun BoardNameDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    type: BoardType? = null,
    onTypeChange: (BoardType) -> Unit = {}
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (type != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == BoardType.ARTICLES,
                            onClick = { onTypeChange(BoardType.ARTICLES) },
                            leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.boards_type_articles), fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = type == BoardType.RECIPES,
                            onClick = { onTypeChange(BoardType.RECIPES) },
                            leadingIcon = { Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(stringResource(R.string.boards_type_recipes), fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.boards_dialog_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.trim().isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
