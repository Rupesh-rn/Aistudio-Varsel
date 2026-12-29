package com.varsel.expensetracker.ui.category

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.varsel.expensetracker.ui.components.keypad.NumericKeypadOutlinedTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.varsel.expensetracker.category.CategoryIconCatalog
import com.varsel.expensetracker.data.local.entity.CategoryEntity
import com.varsel.expensetracker.domain.model.SpendingBucket
import com.varsel.expensetracker.ui.components.CategoryIconGlyph

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(
    viewModel: CategoryViewModel,
    initialTab: CategoryTab = CategoryTab.EXPENSES,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var appliedInitialTab by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialTab) {
        if (!appliedInitialTab) {
            viewModel.selectTab(initialTab)
            appliedInitialTab = true
        }
    }

    // Dialog States
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var defaultCategoryType by remember { mutableStateOf("EXPENSE") }
    var categoryToDelete by remember { mutableStateOf<CategoryEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("category_screen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    when (uiState.selectedTab) {
                        CategoryTab.EXPENSES -> {
                            editingCategory = null
                            defaultCategoryType = "EXPENSE"
                            showCategoryDialog = true
                        }
                        CategoryTab.INCOME -> {
                            editingCategory = null
                            defaultCategoryType = "INCOME"
                            showCategoryDialog = true
                        }
                    }
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = {
                    Text(
                        when (uiState.selectedTab) {
                            CategoryTab.EXPENSES -> "Add Expense Category"
                            CategoryTab.INCOME -> "Add Income Category"
                        }
                    )
                },
                modifier = Modifier.testTag("add_category_fab")
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Stat Summary Cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryMetricChip(
                    title = "Expense",
                    count = uiState.totalExpenseCount,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                    selected = uiState.selectedTab == CategoryTab.EXPENSES,
                    onClick = { viewModel.selectTab(CategoryTab.EXPENSES) }
                )
                SummaryMetricChip(
                    title = "Income",
                    count = uiState.totalIncomeCount,
                    color = Color(0xFF2E7D32),
                    modifier = Modifier.weight(1f),
                    selected = uiState.selectedTab == CategoryTab.INCOME,
                    onClick = { viewModel.selectTab(CategoryTab.INCOME) }
                )
            }

            // Search Bar
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                placeholder = {
                    Text("Search categories or keywords...")
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("category_search_input")
            )

            // Primary Tab Row
            PrimaryTabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = uiState.selectedTab == CategoryTab.EXPENSES,
                    onClick = { viewModel.selectTab(CategoryTab.EXPENSES) },
                    text = { Text("Expenses (${uiState.expenseCategories.size})") },
                    icon = { Icon(Icons.Default.NorthEast, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == CategoryTab.INCOME,
                    onClick = { viewModel.selectTab(CategoryTab.INCOME) },
                    text = { Text("Income (${uiState.incomeCategories.size})") },
                    icon = { Icon(Icons.Default.SouthWest, contentDescription = null) }
                )
            }

            // Tab Content
            when (uiState.selectedTab) {
                CategoryTab.EXPENSES -> {
                    CategoryListView(
                        categories = uiState.expenseCategories,
                        emptyMessage = if (uiState.searchQuery.isBlank()) "No expense categories found." else "No matching expense categories.",
                        onEdit = {
                            editingCategory = it
                            defaultCategoryType = "EXPENSE"
                            showCategoryDialog = true
                        },
                        onDelete = { categoryToDelete = it }
                    )
                }
                CategoryTab.INCOME -> {
                    CategoryListView(
                        categories = uiState.incomeCategories,
                        emptyMessage = if (uiState.searchQuery.isBlank()) "No income categories found." else "No matching income categories.",
                        onEdit = {
                            editingCategory = it
                            defaultCategoryType = "INCOME"
                            showCategoryDialog = true
                        },
                        onDelete = { categoryToDelete = it }
                    )
                }
            }
        }
    }

    // Add / Edit Category Dialog
    if (showCategoryDialog) {
        AddEditCategoryDialog(
            initialCategory = editingCategory,
            defaultType = defaultCategoryType,
            onDismiss = {
                showCategoryDialog = false
                editingCategory = null
            },
            onSave = { id, name, type, colorHex, iconName, budget, keywords, spendingBucket ->
                viewModel.saveCategory(
                    id = id,
                    name = name,
                    type = type,
                    colorHex = colorHex,
                    iconName = iconName,
                    budgetLimit = budget,
                    keywords = keywords,
                    spendingBucket = spendingBucket
                )
                showCategoryDialog = false
                editingCategory = null
            }
        )
    }

    // Delete Category Confirmation Dialog
    categoryToDelete?.let { category ->
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = { Text("Delete Category") },
            text = {
                Text("Are you sure you want to delete category \"${category.name}\"? Existing transactions assigned to this category will not be lost.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCategory(category)
                        categoryToDelete = null
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SummaryMetricChip(
    title: String,
    count: Int,
    color: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) color.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            1.dp,
            if (selected) color else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (selected) color else MaterialTheme.colorScheme.onSurface
                )
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryListView(
    categories: List<CategoryEntity>,
    emptyMessage: String,
    onEdit: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity) -> Unit
) {
    if (categories.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Label,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(categories, key = { it.id }) { category ->
                val categoryColor = remember(category.colorHex) {
                    try {
                        Color(android.graphics.Color.parseColor(category.colorHex))
                    } catch (e: Exception) {
                        Color(0xFF673AB7)
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Category Icon Avatar
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(categoryColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CategoryIconGlyph(
                                categoryOrIconKey = category.iconName.ifBlank { category.name },
                                contentDescription = category.name,
                                tint = categoryColor,
                                iconSize = 24.dp,
                                emojiFontSize = 22.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        // Category Details
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Category Type Badge
                                val typeBadgeText = when (category.type.uppercase()) {
                                    "INCOME" -> "Income"
                                    "BOTH" -> "Universal"
                                    else -> "Expense"
                                }
                                val typeBadgeColor = when (category.type.uppercase()) {
                                    "INCOME" -> Color(0xFF2E7D32)
                                    "BOTH" -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.error
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = typeBadgeColor.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = typeBadgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = typeBadgeColor
                                        ),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }

                                // 50/30/20 Bucket Badge (Expense / Universal categories)
                                if (!category.type.equals("INCOME", ignoreCase = true)) {
                                    val resolvedBucket = SpendingBucket.resolve(
                                        explicitBucket = category.spendingBucket,
                                        categoryName = category.name,
                                        keywords = category.keywords
                                    )
                                    if (resolvedBucket != null) {
                                        val bucketColor = when (resolvedBucket) {
                                            SpendingBucket.NEED -> Color(0xFF4338CA)
                                            SpendingBucket.WANT -> Color(0xFFD97706)
                                            SpendingBucket.SAVINGS -> Color(0xFF059669)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = bucketColor.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = resolvedBucket.singularLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = bucketColor
                                                ),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Budget Info
                            if (category.budgetLimit > 0.0) {
                                Text(
                                    text = "Monthly Budget: $${"%.2f".format(category.budgetLimit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            // Keywords chips
                            if (category.keywords.isNotBlank()) {
                                val keywordList = category.keywords.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .take(4)

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    keywordList.forEach { kw ->
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = kw,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Actions
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onEdit(category) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit category",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = { onDelete(category) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete category",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditCategoryDialog(
    initialCategory: CategoryEntity?,
    defaultType: String,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, type: String, colorHex: String, iconName: String, budget: Double, keywords: String, spendingBucket: String?) -> Unit
) {
    var name by remember { mutableStateOf(initialCategory?.name ?: "") }
    var selectedType by remember {
        mutableStateOf(initialCategory?.type?.uppercase() ?: defaultType)
    }
    var selectedBucket by remember {
        mutableStateOf(
            SpendingBucket.resolve(
                explicitBucket = initialCategory?.spendingBucket,
                categoryName = initialCategory?.name.orEmpty(),
                keywords = initialCategory?.keywords.orEmpty()
            )
        )
    }
    var selectedIconKey by remember {
        mutableStateOf(initialCategory?.iconName?.ifBlank { "ic_restaurant" } ?: "ic_restaurant")
    }
    var selectedPickerTab by remember {
        mutableStateOf(if (CategoryIconCatalog.isEmojiKey(selectedIconKey)) 1 else 0)
    }
    var customEmojiText by remember {
        mutableStateOf(CategoryIconCatalog.emojiFor(selectedIconKey).orEmpty())
    }
    var customEmojiError by remember { mutableStateOf<String?>(null) }
    var selectedColorHex by remember {
        mutableStateOf(initialCategory?.colorHex?.ifBlank { "#4CAF50" } ?: "#4CAF50")
    }
    var budgetText by remember {
        mutableStateOf(if (initialCategory != null && initialCategory.budgetLimit > 0) initialCategory.budgetLimit.toString() else "")
    }
    var keywords by remember { mutableStateOf(initialCategory?.keywords ?: "") }

    var isError by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Text(
                    text = if (initialCategory == null) "Create Category" else "Edit Category",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Category Type Selector
                    Text(
                        text = "Category Type",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("EXPENSE" to "Expense", "INCOME" to "Income", "BOTH" to "Both").forEach { (typeKey, typeLabel) ->
                            FilterChip(
                                selected = selectedType == typeKey,
                                onClick = { selectedType = typeKey },
                                label = { Text(typeLabel) },
                                leadingIcon = if (selectedType == typeKey) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Category Name Field
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            isError = it.isBlank()
                        },
                        label = { Text("Category Name *") },
                        placeholder = { Text("e.g. Dining, Freelance, Groceries") },
                        isError = isError,
                        supportingText = if (isError) {
                            { Text("Category name cannot be empty") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Icon / Emoji Selector with Live Preview
                    val parsedColor = remember(selectedColorHex) {
                        try {
                            Color(android.graphics.Color.parseColor(selectedColorHex))
                        } catch (e: Exception) {
                            Color.Unspecified
                        }
                    }
                    val effectivePreviewColor = if (parsedColor == Color.Unspecified) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        parsedColor
                    }
                    val selectedEmoji = CategoryIconCatalog.emojiFor(selectedIconKey)
                    val selectedIconOption = CategoryIconCatalog.availableIcons.firstOrNull {
                        it.key.equals(selectedIconKey, ignoreCase = true)
                    }
                    val selectedEmojiLabel = if (selectedEmoji != null) "Emoji" else null

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(effectivePreviewColor.copy(alpha = 0.16f))
                                    .border(1.5.dp, effectivePreviewColor.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                CategoryIconGlyph(
                                    categoryOrIconKey = selectedIconKey,
                                    contentDescription = selectedEmojiLabel ?: selectedIconOption?.label ?: "Selected icon",
                                    tint = effectivePreviewColor,
                                    iconSize = 22.dp,
                                    emojiFontSize = 22.sp
                                )
                            }
                            Column {
                                Text(
                                    text = "Choose Icon or Emoji",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = selectedEmojiLabel ?: selectedIconOption?.label ?: "Select an icon",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Segmented Tabs: Icons | Emojis
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(0 to "Icons", 1 to "Emojis").forEach { (tabIndex, label) ->
                                val isSelected = selectedPickerTab == tabIndex
                                Surface(
                                    onClick = { selectedPickerTab = tabIndex },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    tonalElevation = if (isSelected) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("category_picker_tab_${label.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = selectedPickerTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "category_icon_emoji_picker"
                    ) { activeTab ->
                        if (activeTab == 0) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(5),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(CategoryIconCatalog.availableIcons, key = { it.key }) { iconOption ->
                                    val isSelected = selectedIconKey.equals(iconOption.key, ignoreCase = true)

                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) effectivePreviewColor.copy(alpha = 0.2f)
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            )
                                            .border(
                                                width = if (isSelected) 2.dp else 0.dp,
                                                color = if (isSelected) effectivePreviewColor else Color.Transparent,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable {
                                                selectedIconKey = iconOption.key
                                                customEmojiError = null
                                            }
                                            .testTag("icon_option_${iconOption.key}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = iconOption.icon,
                                            contentDescription = iconOption.label,
                                            tint = if (isSelected) effectivePreviewColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = customEmojiText,
                                onValueChange = { rawInput ->
                                    if (rawInput.isBlank()) {
                                        customEmojiText = ""
                                        customEmojiError = null
                                        return@OutlinedTextField
                                    }
                                    val extracted = CategoryIconCatalog.extractSingleEmoji(rawInput)
                                    if (extracted != null) {
                                        customEmojiText = extracted
                                        selectedIconKey = CategoryIconCatalog.encodeEmoji(extracted)
                                        customEmojiError = null
                                    } else {
                                        customEmojiError = "Enter a single emoji from your keyboard"
                                    }
                                },
                                label = { Text("Emoji") },
                                placeholder = { Text("Tap to pick from keyboard") },
                                singleLine = true,
                                isError = customEmojiError != null,
                                supportingText = {
                                    Text(
                                        text = customEmojiError ?: "Use the emoji key on your keyboard or paste any emoji"
                                    )
                                },
                                trailingIcon = if (customEmojiText.isNotEmpty()) {
                                    {
                                        IconButton(
                                            onClick = {
                                                customEmojiText = ""
                                                customEmojiError = null
                                            },
                                            modifier = Modifier.testTag("clear_custom_emoji_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Clear custom emoji"
                                            )
                                        }
                                    }
                                } else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_emoji_input")
                            )
                        }
                    }

                    // Color Selector
                    Text(
                        text = "Choose Color",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryIconCatalog.availableColorHexes.forEach { colorHex ->
                            val color = try {
                                Color(android.graphics.Color.parseColor(colorHex))
                            } catch (e: Exception) {
                                Color.Gray
                            }
                            val isSelected = selectedColorHex.equals(colorHex, ignoreCase = true)

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .clickable { selectedColorHex = colorHex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 50/30/20 Spending Bucket & Budget Limit (applicable to expenses)
                    if (selectedType != "INCOME") {
                        Text(
                            text = "50/30/20 Bucket",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpendingBucket.entries.forEach { bucket ->
                                val isSelected = selectedBucket == bucket
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedBucket = bucket },
                                    label = {
                                        Text(
                                            text = bucket.singularLabel,
                                            maxLines = 1
                                        )
                                    },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("category_bucket_${bucket.name.lowercase()}")
                                )
                            }
                        }

                        NumericKeypadOutlinedTextField(
                            value = budgetText,
                            onValueChange = { budgetText = it },
                            label = { Text("Monthly Budget Limit (Optional)") },
                            placeholder = { Text("0.00") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Auto-categorization Keywords
                    OutlinedTextField(
                        value = keywords,
                        onValueChange = { keywords = it },
                        label = { Text("Auto-Match Keywords (Optional)") },
                        placeholder = { Text("e.g. SWIGGY, ZOMATO, MCDONALD") },
                        supportingText = {
                            Text("Separate multiple keywords with commas. SMS and statement transactions matching these keywords will be auto-assigned.")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Dialog Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                isError = true
                                return@Button
                            }
                            val budget = budgetText.toDoubleOrNull() ?: 0.0
                            onSave(
                                initialCategory?.id ?: 0L,
                                name.trim(),
                                selectedType,
                                selectedColorHex,
                                selectedIconKey,
                                budget,
                                keywords.trim(),
                                if (selectedType == "INCOME") null else selectedBucket?.name
                            )
                        }
                    ) {
                        Text(if (initialCategory == null) "Create" else "Save")
                    }
                }
            }
        }
    }
}


