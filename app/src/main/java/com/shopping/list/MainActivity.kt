package com.shopping.list

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                // The app is Hebrew-only, so always lay out right-to-left.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ShoppingScreen()
                }
            }
        }
    }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Color(0xFF81C784))
        else -> lightColorScheme(primary = Color(0xFF2E7D32))
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** "חלב 2" → ("חלב", 2). A trailing number is treated as the quantity. */
private fun parseInput(text: String): Pair<String, Int> {
    val match = Regex("""^(.*\S)\s+(\d{1,3})$""").find(text.trim())
    return if (match != null) {
        match.groupValues[1] to match.groupValues[2].toInt().coerceAtLeast(1)
    } else {
        text.trim() to 1
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingScreen(vm: ShoppingViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Item?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var listsOpen by remember { mutableStateOf(false) }
    var newListDialog by remember { mutableStateOf(false) }
    var renameDialog by remember { mutableStateOf(false) }
    var confirmDeleteList by remember { mutableStateOf(false) }

    val sorted = vm.items.sortedBy { it.checked }
    val remaining = vm.items.count { !it.checked }
    val hasChecked = vm.items.any { it.checked }

    fun showUndo(message: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, "בטל", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // Tap the title to switch between lists.
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { listsOpen = true },
                        ) {
                            Column(Modifier.weight(1f, fill = false)) {
                                Text(
                                    vm.current.name,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (vm.items.isEmpty()) "הרשימה ריקה" else "נותרו $remaining מתוך ${vm.items.size}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "החלפת רשימה")
                        }
                        DropdownMenu(expanded = listsOpen, onDismissRequest = { listsOpen = false }) {
                            vm.lists.forEach { list ->
                                val left = list.items.count { !it.checked }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (left > 0) "${list.name} ($left)" else list.name,
                                            fontWeight = if (list.id == vm.currentId) FontWeight.Bold else null,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = {
                                        if (list.id == vm.currentId) {
                                            Icon(Icons.Filled.Check, contentDescription = null)
                                        } else {
                                            Spacer(Modifier.size(24.dp))
                                        }
                                    },
                                    onClick = {
                                        listsOpen = false
                                        vm.selectList(list)
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("רשימה חדשה") },
                                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                onClick = {
                                    listsOpen = false
                                    newListDialog = true
                                },
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, vm.shareText())
                        }
                        context.startActivity(Intent.createChooser(send, "שיתוף הרשימה"))
                    }) { Icon(Icons.Filled.Share, contentDescription = "שיתוף") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "עוד")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("מחק פריטים שנקנו") },
                                enabled = hasChecked,
                                onClick = {
                                    menuOpen = false
                                    val n = vm.clearChecked()
                                    showUndo("נמחקו $n פריטים") { vm.undoClear() }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("נקה את כל הרשימה") },
                                enabled = vm.items.isNotEmpty(),
                                onClick = {
                                    menuOpen = false
                                    confirmClearAll = true
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("רשימה חדשה") },
                                onClick = {
                                    menuOpen = false
                                    newListDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("שינוי שם הרשימה") },
                                onClick = {
                                    menuOpen = false
                                    renameDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("מחיקת הרשימה") },
                                onClick = {
                                    menuOpen = false
                                    confirmDeleteList = true
                                },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                expandedHeight = 56.dp,
            )
        },
        bottomBar = {
            AddBar(
                onAdd = { text ->
                    val (name, qty) = parseInput(text)
                    vm.add(name, qty)
                },
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (vm.items.isEmpty()) {
            EmptyState(Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + 4.dp,
                ),
            ) {
                items(sorted, key = { it.id }) { item ->
                    SwipeableRow(
                        item = item,
                        onToggle = { vm.toggle(item) },
                        onLongPress = { editing = item },
                        onQuantity = { delta -> vm.changeQuantity(item, delta) },
                        onDelete = {
                            if (vm.delete(item)) showUndo("\"${item.name}\" נמחק") { vm.undoDelete() }
                        },
                        modifier = Modifier.animateItem(),
                    )
                    HorizontalDivider(thickness = 0.5.dp)
                }
            }
        }
    }

    editing?.let { item ->
        EditDialog(
            item = item,
            onDismiss = { editing = null },
            onSave = { name, qty ->
                vm.edit(item, name, qty)
                editing = null
            },
        )
    }

    if (newListDialog) {
        NameDialog(
            title = "רשימה חדשה",
            initial = "",
            confirmLabel = "צור",
            onDismiss = { newListDialog = false },
            onConfirm = { name ->
                vm.addList(name)
                newListDialog = false
            },
        )
    }

    if (renameDialog) {
        val list = vm.current
        NameDialog(
            title = "שינוי שם הרשימה",
            initial = list.name,
            confirmLabel = "שמור",
            onDismiss = { renameDialog = false },
            onConfirm = { name ->
                vm.renameList(list, name)
                renameDialog = false
            },
        )
    }

    if (confirmDeleteList) {
        val list = vm.current
        AlertDialog(
            onDismissRequest = { confirmDeleteList = false },
            title = { Text("למחוק את הרשימה \"${list.name}\"?") },
            text = {
                if (list.items.isNotEmpty()) Text("כל ${list.items.size} הפריטים שבה יימחקו.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteList = false
                    vm.deleteList(list)
                    showUndo("הרשימה \"${list.name}\" נמחקה") { vm.undoDeleteList() }
                }) { Text("מחק") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteList = false }) { Text("ביטול") } },
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("לנקות את כל הרשימה?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearAll = false
                    val n = vm.clearAll()
                    showUndo("נמחקו $n פריטים") { vm.undoClear() }
                }) { Text("נקה") }
            },
            dismissButton = { TextButton(onClick = { confirmClearAll = false }) { Text("ביטול") } },
        )
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.ShoppingCart,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
        )
        Spacer(Modifier.size(8.dp))
        Text("אין פריטים ברשימה", fontWeight = FontWeight.Bold)
        Text(
            "הקלד פריט למטה. מספר בסוף = כמות\n(למשל: ביצים 2)",
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddBar(onAdd: (String) -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) {
            onAdd(text)
            text = ""
        }
    }
    Surface(tonalElevation = 3.dp, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("הוסף פריט…", fontSize = 15.sp) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                // Keep the keyboard open after adding, so several items can be typed in a row.
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            FilledIconButton(onClick = submit, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "הוסף")
            }
        }
    }
}

@Composable
private fun SwipeableRow(
    item: Item,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onQuantity: (Int) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) onDelete()
            false // the row is removed from the list, so don't keep it in the dismissed state
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                },
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "מחק",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
    ) {
        ItemRow(item, onToggle, onLongPress, onQuantity)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(
    item: Item,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onQuantity: (Int) -> Unit,
) {
    val faded = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    Surface {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .combinedClickable(onClick = onToggle, onLongClick = onLongPress)
                .padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = item.checked, onCheckedChange = { onToggle() })
            Text(
                text = item.name,
                fontSize = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                color = if (item.checked) faded else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (item.checked) {
                if (item.quantity > 1) {
                    Text("×${item.quantity}", color = faded, modifier = Modifier.padding(horizontal = 12.dp))
                }
            } else {
                QtyButton("−", enabled = item.quantity > 1) { onQuantity(-1) }
                Text(
                    "${item.quantity}",
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(24.dp),
                )
                QtyButton("+") { onQuantity(1) }
            }
        }
    }
}

@Composable
private fun QtyButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(40.dp),
    ) { Text(label, fontSize = 20.sp) }
}

@Composable
private fun EditDialog(item: Item, onDismiss: () -> Unit, onSave: (String, Int) -> Unit) {
    var name by remember { mutableStateOf(item.name) }
    var qty by remember { mutableStateOf(item.quantity.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("עריכת פריט") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("שם") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = qty,
                    onValueChange = { v -> qty = v.filter { it.isDigit() }.take(3) },
                    label = { Text("כמות") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, qty.toIntOrNull() ?: 1) },
                enabled = name.isNotBlank(),
            ) { Text("שמור") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("למשל: סופר, פארם, חג") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onConfirm(name) }),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}
