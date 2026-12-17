package com.shopping.list

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.toArgb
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
        enableEdgeToEdge(
            // Header colours are dark in every style, so status-bar icons are always light.
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            val vm: ShoppingViewModel = viewModel()
            val style = paperStyle(vm.styleId)
            SideEffect { window.decorView.setBackgroundColor(style.page.toArgb()) }
            MaterialTheme(colorScheme = style.colorScheme(), typography = rubikTypography()) {
                // The app is Hebrew-only, so always lay out right-to-left.
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalPaper provides style,
                    LocalItemFont provides itemFont(if (vm.fontId == AUTO_FONT) style.fontId else vm.fontId),
                ) {
                    ShoppingScreen(vm)
                }
            }
        }
    }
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
private fun ShoppingScreen(vm: ShoppingViewModel) {
    val paper = LocalPaper.current
    val font = LocalItemFont.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var editing by remember { mutableStateOf<Item?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var listsOpen by remember { mutableStateOf(false) }
    var newListDialog by remember { mutableStateOf(false) }
    var renameDialog by remember { mutableStateOf(false) }
    var confirmDeleteList by remember { mutableStateOf(false) }
    var styleDialog by remember { mutableStateOf(false) }
    var settingsDialog by remember { mutableStateOf(false) }
    var fontDialog by remember { mutableStateOf(false) }
    var voiceDialog by remember { mutableStateOf(false) }

    // ---- Add bar text and voice input ----
    var draft by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val voice = remember { VoiceInput(context.applicationContext, scope) }
    DisposableEffect(Unit) { onDispose { voice.destroy() } }

    fun voiceError(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message, withDismissAction = true, duration = SnackbarDuration.Long)
        }
    }

    fun startVoice() {
        when (vm.voiceEngine) {
            VoiceEngine.Device -> voice.startDevice(
                onPartial = { draft = it },
                onResult = { draft = it },
                onError = ::voiceError,
            )
            VoiceEngine.Cloud -> voice.startCloud(vm.cloudKey, onResult = { draft = it }, onError = ::voiceError)
            VoiceEngine.Dialog -> Unit // handled by the activity launcher below
        }
    }

    val googleDialog = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            ?.takeIf { it.isNotBlank() }?.let { draft = it }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoice() else voiceError("כדי לזהות דיבור צריך לאשר גישה למיקרופון.")
    }

    fun onMic() {
        if (voice.isActive) {
            voice.stop()
            return
        }
        if (vm.voiceEngine == VoiceEngine.Dialog) {
            try {
                googleDialog.launch(recognizeIntent(prompt = true))
            } catch (_: ActivityNotFoundException) {
                voiceError("לא נמצא במכשיר חלון זיהוי דיבור של גוגל. בחר מנוע אחר בהגדרות ← זיהוי דיבור.")
            }
            return
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) startVoice() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }
    var showBought by remember { mutableStateOf(false) }

    // Bought items leave the list but are kept, folded into a "נקנו" section at the bottom.
    val pending = vm.items.filter { !it.checked }
    val bought = vm.items.filter { it.checked }

    fun showUndo(message: String, undo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, "בטל", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    Scaffold(
        containerColor = paper.page,
        topBar = {
            TopAppBar(
                title = {
                    // Tap the title to switch between lists.
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { listsOpen = true }
                                .padding(end = 4.dp),
                        ) {
                            Column(Modifier.weight(1f, fill = false)) {
                                Text(
                                    vm.current.name,
                                    fontFamily = font.family,
                                    fontSize = font.size(18f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 26.sp,
                                )
                                Text(
                                    when {
                                        vm.items.isEmpty() -> "הרשימה ריקה"
                                        pending.isEmpty() -> "הכל נקנה ✓"
                                        else -> "נותרו ${pending.size} פריטים"
                                    },
                                    fontSize = 12.sp,
                                    color = paper.onHeader.copy(alpha = 0.8f),
                                    lineHeight = 14.sp,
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
                                        showBought = false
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
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "עוד")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("הגדרות") },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    settingsDialog = true
                                },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("מחק פריטים שנקנו") },
                                enabled = bought.isNotEmpty(),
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
                    containerColor = paper.header,
                    titleContentColor = paper.onHeader,
                    actionIconContentColor = paper.onHeader,
                ),
                expandedHeight = 56.dp,
            )
        },
        bottomBar = {
            AddBar(
                text = draft,
                onTextChange = { draft = it },
                onAdd = {
                    if (draft.isNotBlank()) {
                        val (name, qty) = parseInput(draft)
                        vm.add(name, qty)
                        draft = ""
                    }
                },
                voiceState = voice.state,
                onMic = ::onMic,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val top = padding.calculateTopPadding()
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // Every list row is RowHeight tall, so the scroll offset within the first
                    // visible row is all that's needed to keep the page lines under the rows.
                    val offset = if (vm.items.isEmpty()) 0 else listState.firstVisibleItemScrollOffset
                    drawPaper(paper, phase = top.toPx() - offset, top = top.toPx())
                },
        ) {
            if (vm.items.isEmpty()) {
                EmptyState(Modifier.padding(padding))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = top,
                        bottom = padding.calculateBottomPadding() + RowHeight,
                    ),
                ) {
                    items(pending, key = { it.id }) { item ->
                        SwipeableRow(
                            item = item,
                            onToggle = {
                                vm.toggle(item)
                                showUndo("✓ \"${item.name}\" נקנה") { vm.toggle(item) }
                            },
                            onLongPress = { editing = item },
                            onQuantity = { delta -> vm.changeQuantity(item, delta) },
                            onDelete = {
                                if (vm.delete(item)) showUndo("\"${item.name}\" נמחק") { vm.undoDelete() }
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (pending.isEmpty()) {
                        item(key = "all-done") {
                            AllDoneRow(Modifier.animateItem())
                        }
                    }
                    if (bought.isNotEmpty()) {
                        item(key = "bought-header") {
                            BoughtHeader(
                                count = bought.size,
                                expanded = showBought,
                                onToggle = { showBought = !showBought },
                                onClear = {
                                    val n = vm.clearChecked()
                                    showUndo("נמחקו $n פריטים") { vm.undoClear() }
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (showBought) {
                            items(bought, key = { it.id }) { item ->
                                SwipeableRow(
                                    item = item,
                                    onToggle = { vm.toggle(item) },
                                    onLongPress = { editing = item },
                                    onQuantity = {},
                                    onDelete = {
                                        if (vm.delete(item)) showUndo("\"${item.name}\" נמחק") { vm.undoDelete() }
                                    },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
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

    if (settingsDialog) {
        SettingsDialog(
            styleName = paper.name,
            fontName = if (vm.fontId == AUTO_FONT) "אוטומטי (${font.name})" else font.name,
            voiceName = vm.voiceEngine.title,
            onOpenVoice = {
                settingsDialog = false
                voiceDialog = true
            },
            onOpenStyle = {
                settingsDialog = false
                styleDialog = true
            },
            onOpenFont = {
                settingsDialog = false
                fontDialog = true
            },
            onDismiss = { settingsDialog = false },
        )
    }

    if (voiceDialog) {
        VoiceDialog(
            engine = vm.voiceEngine,
            cloudKey = vm.cloudKey,
            onEngine = vm::chooseVoiceEngine,
            onCloudKey = vm::saveCloudKey,
            onDismiss = { voiceDialog = false },
        )
    }

    if (fontDialog) {
        FontDialog(
            selected = vm.fontId,
            paperFont = itemFont(paper.fontId),
            onSelect = {
                vm.setFont(it)
                fontDialog = false
            },
            onDismiss = { fontDialog = false },
        )
    }

    if (styleDialog) {
        StyleDialog(
            selected = vm.styleId,
            onSelect = {
                vm.setStyle(it)
                styleDialog = false
            },
            onDismiss = { styleDialog = false },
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
                showBought = false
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
            text = { Text("גם הפריטים שנקנו יימחקו.") },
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
    val paper = LocalPaper.current
    val font = LocalItemFont.current
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(paper.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.ShoppingCart,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = paper.accent,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "הרשימה ריקה",
            fontFamily = font.family,
            fontSize = font.size(20f),
            color = paper.ink,
        )
        Text(
            "הקלד פריט למטה. מספר בסוף = כמות\n(למשל: ביצים 2)",
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            color = paper.ink.copy(alpha = 0.65f),
        )
    }
}

@Composable
private fun AllDoneRow(modifier: Modifier = Modifier) {
    val paper = LocalPaper.current
    val font = LocalItemFont.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            "🎉 כל הפריטים נקנו!",
            fontFamily = font.family,
            fontSize = font.size(16f),
            color = paper.accent,
        )
    }
}

@Composable
private fun BoughtHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val paper = LocalPaper.current
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight)
            .clickable(onClick = onToggle)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = paper.accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            "נקנו ($count)",
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            color = paper.ink.copy(alpha = 0.75f),
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = if (expanded) "הסתר" else "הצג",
            tint = paper.ink.copy(alpha = 0.75f),
            modifier = Modifier.rotate(rotation),
        )
        Spacer(Modifier.weight(1f))
        if (expanded) {
            TextButton(onClick = onClear) { Text("מחק הכל", fontSize = 13.sp) }
        }
    }
}

@Composable
private fun AddBar(
    text: String,
    onTextChange: (String) -> Unit,
    onAdd: () -> Unit,
    voiceState: VoiceState,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val paper = LocalPaper.current
    val listening = voiceState is VoiceState.Listening
    val level = (voiceState as? VoiceState.Listening)?.level ?: 0f
    val pulse by animateFloatAsState(if (listening) 1f + level * 0.35f else 1f, label = "mic")
    Box(modifier = Modifier.background(paper.bar).then(modifier)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        when (voiceState) {
                            is VoiceState.Listening -> "מקשיב… דבר עכשיו"
                            VoiceState.Working -> "מזהה…"
                            VoiceState.Idle -> "הוסף פריט…"
                        },
                        fontSize = 15.sp,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                // Keep the keyboard open after adding, so several items can be typed in a row.
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = paper.page,
                    unfocusedContainerColor = paper.page,
                    unfocusedBorderColor = paper.ink.copy(alpha = 0.25f),
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            // Microphone: tap to speak, tap again to stop. Red and pulsing while listening.
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (voiceState == VoiceState.Working) {
                    CircularProgressIndicator(Modifier.size(40.dp), strokeWidth = 2.dp, color = paper.accent)
                }
                IconButton(
                    onClick = onMic,
                    modifier = Modifier
                        .size(44.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(if (listening) MaterialTheme.colorScheme.error else paper.accent.copy(alpha = 0.12f)),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_mic),
                        contentDescription = if (listening) "הפסק הקלטה" else "הוספה בדיבור",
                        tint = if (listening) MaterialTheme.colorScheme.onError else paper.accent,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            FilledIconButton(onClick = onAdd, modifier = Modifier.size(48.dp)) {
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
            // Rows are see-through so the paper texture shows; the red strip is drawn only while swiping.
            if (state.dismissDirection != SwipeToDismissBoxValue.Settled) Box(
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
        ItemRow(
            item = item,
            swiping = state.dismissDirection != SwipeToDismissBoxValue.Settled,
            onToggle = onToggle,
            onLongPress = onLongPress,
            onQuantity = onQuantity,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ItemRow(
    item: Item,
    swiping: Boolean,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
    onQuantity: (Int) -> Unit,
) {
    val paper = LocalPaper.current
    val font = LocalItemFont.current
    val color = if (item.checked) paper.inkFaded else paper.ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .drawBehind { if (swiping) drawPaper(paper, texture = false) }
            .combinedClickable(onClick = onToggle, onLongClick = onLongPress)
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = item.checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = paper.accent,
                uncheckedColor = paper.ink.copy(alpha = 0.55f),
                checkmarkColor = paper.onAccent,
            ),
        )
        Spacer(Modifier.width(if (paper.margin != null) 10.dp else 2.dp))
        Text(
            text = item.name,
            fontFamily = font.family,
            fontSize = font.size(16f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textDecoration = if (item.checked) TextDecoration.LineThrough else null,
            color = color,
            modifier = Modifier.weight(1f),
        )
        if (item.checked) {
            if (item.quantity > 1) {
                Text(
                    "×${item.quantity}",
                    color = color,
                    fontFamily = font.family,
                    fontSize = font.size(15f),
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        } else {
            QtyButton("−", enabled = item.quantity > 1) { onQuantity(-1) }
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (item.quantity > 1) paper.accent.copy(alpha = 0.15f) else paper.page.copy(alpha = 0f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${item.quantity}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = paper.ink,
                    textAlign = TextAlign.Center,
                )
            }
            QtyButton("+") { onQuantity(1) }
        }
    }
}

@Composable
private fun QtyButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val paper = LocalPaper.current
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(40.dp),
    ) {
        Text(
            label,
            fontSize = 22.sp,
            color = if (enabled) paper.accent else paper.ink.copy(alpha = 0.2f),
        )
    }
}

@Composable
private fun StyleDialog(selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("עיצוב ורקע") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PaperStyles.forEach { style ->
                    val isSelected = style.id == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(style.id) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // A small swatch of the paper, with its header strip on top.
                        Column(
                            Modifier
                                .size(width = 52.dp, height = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(8.dp),
                                ),
                        ) {
                            Box(Modifier.fillMaxWidth().height(10.dp).background(style.header))
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .drawBehind { drawPaper(style) },
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            style.name,
                            fontFamily = itemFont(style.fontId).family,
                            fontSize = itemFont(style.fontId).size(15f),
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(Icons.Filled.Check, contentDescription = "נבחר", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        // Picking a style closes the dialog; tapping outside also closes it.
        confirmButton = {},
    )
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

@Composable
private fun FontDialog(
    selected: String,
    paperFont: ItemFont,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    @Composable
    fun Option(id: String, title: String, family: androidx.compose.ui.text.font.FontFamily, size: androidx.compose.ui.unit.TextUnit) {
        val isSelected = id == selected
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelect(id) }
                .padding(vertical = 6.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("חלב, לחם, ביצים", fontFamily = family, fontSize = size, maxLines = 1)
            }
            if (isSelected) {
                Icon(Icons.Filled.Check, contentDescription = "נבחר", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("גופן") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Option(AUTO_FONT, "אוטומטי – לפי העיצוב (${paperFont.name})", paperFont.family, paperFont.size(17f))
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                ItemFonts.forEach { f -> Option(f.id, f.name, f.family, f.size(17f)) }
            }
        },
        // Picking a font closes the dialog; tapping outside also closes it.
        confirmButton = {},
    )
}
