package com.sodo.filemanager.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as listItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.hapticfeedback.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sodo.filemanager.data.ClipMode
import com.sodo.filemanager.data.FileItem
import com.sodo.filemanager.data.Screen
import com.sodo.filemanager.data.SortKey
import com.sodo.filemanager.ui.FileManagerViewModel
import com.sodo.filemanager.ui.formatBytes
import com.sodo.filemanager.ui.formatDate
import com.sodo.filemanager.ui.iconFor
import com.sodo.filemanager.ui.iconTint
import com.sodo.filemanager.ui.mimeTypeOf
import com.sodo.filemanager.ui.openFile
import com.sodo.filemanager.ui.shareFile
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BrowserScreen(vm: FileManagerViewModel) {
    val ui by vm.ui.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var searchActive by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var selectionMenu by remember { mutableStateOf(false) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var detailsTarget by remember { mutableStateOf<FileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<List<FileItem>?>(null) }

    LaunchedEffect(ui.message) {
        val message = ui.message
        if (message != null) {
            snackbar.showSnackbar(message)
            vm.clearMessage()
        }
    }

    BackHandler(
        enabled = ui.selected.isNotEmpty() || searchActive || ui.currentDir.parentFile != null
    ) {
        when {
            ui.selected.isNotEmpty() -> vm.clearSelection()
            searchActive -> {
                searchActive = false
                vm.clearQuery()
            }
            else -> vm.up()
        }
    }

    val onItemClick: (FileItem) -> Unit = { item ->
        when {
            ui.selected.isNotEmpty() -> vm.toggleSelection(item.path)
            item.isDirectory -> vm.load(item.file)
            item.file.canRead() -> openFile(context, item.file)?.let(vm::showMessage)
            else -> scope.launch {
                val cached = vm.copyToCache(item)
                if (cached == null) {
                    vm.showMessage("يتطلب فتح هذا الملف صلاحية الروت")
                } else {
                    openFile(context, cached)?.let(vm::showMessage)
                }
            }
        }
    }
    val onItemLongClick: (FileItem) -> Unit = { item -> vm.toggleSelection(item.path) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            when {
                ui.selected.isNotEmpty() -> {
                    TopAppBar(
                        title = { Text("${ui.selected.size} محدد") },
                        navigationIcon = {
                            IconButton(onClick = vm::clearSelection) {
                                Icon(Icons.Default.Close, contentDescription = "إلغاء التحديد")
                            }
                        },
                        actions = {
                            IconButton(onClick = vm::copySelected) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "نسخ")
                            }
                            IconButton(onClick = vm::cutSelected) {
                                Icon(Icons.Default.ContentCut, contentDescription = "قص")
                            }
                            IconButton(onClick = { deleteTarget = vm.selectedItems() }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف")
                            }
                            Box {
                                IconButton(onClick = { selectionMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "المزيد")
                                }
                                DropdownMenu(
                                    expanded = selectionMenu,
                                    onDismissRequest = { selectionMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("تحديد الكل") },
                                        leadingIcon = { Icon(Icons.Default.SelectAll, null) },
                                        onClick = {
                                            selectionMenu = false
                                            vm.selectAll()
                                        },
                                    )
                                    val single = vm.selectedItems().singleOrNull()
                                    if (single != null) {
                                        DropdownMenuItem(
                                            text = { Text("إعادة تسمية") },
                                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                                            onClick = {
                                                selectionMenu = false
                                                renameTarget = single
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("معلومات") },
                                            leadingIcon = { Icon(Icons.Default.Info, null) },
                                            onClick = {
                                                selectionMenu = false
                                                detailsTarget = single
                                            },
                                        )
                                        if (!single.isDirectory) {
                                            DropdownMenuItem(
                                                text = { Text("مشاركة") },
                                                leadingIcon = { Icon(Icons.Default.Share, null) },
                                                onClick = {
                                                    selectionMenu = false
                                                    shareFile(context, single.file)?.let(vm::showMessage)
                                                },
                                            )
                                        }
                                    }
                                    DropdownMenuItem(
                                        text = { Text("ضغط إلى ZIP") },
                                        leadingIcon = { Icon(Icons.Default.Archive, null) },
                                        onClick = {
                                            selectionMenu = false
                                            vm.zipSelected()
                                        },
                                    )
                                    if (single != null && single.name.endsWith(".zip", true)) {
                                        DropdownMenuItem(
                                            text = { Text("فك الضغط") },
                                            leadingIcon = { Icon(Icons.Default.Unarchive, null) },
                                            onClick = {
                                                selectionMenu = false
                                                vm.unzipSelected()
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }

                searchActive -> {
                    TopAppBar(
                        title = {
                            OutlinedTextField(
                                value = ui.query,
                                onValueChange = vm::setQuery,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("ابحث في المجلد الحالي") },
                                singleLine = true,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                searchActive = false
                                vm.clearQuery()
                            }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                            }
                        },
                    )
                }

                else -> {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = ui.currentDir.name.ifEmpty { "التخزين" },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = ui.currentDir.absolutePath,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = vm::up,
                                enabled = ui.currentDir.parentFile != null,
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "أعلى")
                            }
                        },
                        actions = {
                            if (vm.rootGranted) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = "وضع الروت مفعّل",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp)
                                        .size(20.dp),
                                )
                            }
                            IconButton(onClick = { searchActive = true }) {
                                Icon(Icons.Default.Search, contentDescription = "بحث")
                            }
                            Box {
                                IconButton(onClick = { sortMenu = true }) {
                                    Icon(Icons.Default.Sort, contentDescription = "ترتيب")
                                }
                                DropdownMenu(
                                    expanded = sortMenu,
                                    onDismissRequest = { sortMenu = false },
                                ) {
                                    SortKey.entries.forEach { key ->
                                        DropdownMenuItem(
                                            text = { Text(key.label) },
                                            trailingIcon = {
                                                if (prefs.sortKey == key) {
                                                    Icon(Icons.Default.Check, null)
                                                }
                                            },
                                            onClick = {
                                                vm.setSort(key)
                                                sortMenu = false
                                            },
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(if (prefs.sortAsc) "تنازلي" else "تصاعدي") },
                                        leadingIcon = {
                                            Icon(
                                                if (prefs.sortAsc) Icons.Default.ArrowDownward
                                                else Icons.Default.ArrowUpward,
                                                null,
                                            )
                                        },
                                        onClick = {
                                            vm.setSort(prefs.sortKey)
                                            sortMenu = false
                                        },
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { moreMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "المزيد")
                                }
                                DropdownMenu(
                                    expanded = moreMenu,
                                    onDismissRequest = { moreMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("مجلد جديد") },
                                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) },
                                        onClick = {
                                            moreMenu = false
                                            newFolderDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (prefs.showHidden) "إخفاء الملفات المخفية"
                                                else "إظهار الملفات المخفية"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (prefs.showHidden) Icons.Default.VisibilityOff
                                                else Icons.Default.Visibility,
                                                null,
                                            )
                                        },
                                        onClick = {
                                            moreMenu = false
                                            vm.setShowHidden(!prefs.showHidden)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (prefs.grid) "عرض كقائمة" else "عرض شبكي") },
                                        leadingIcon = {
                                            Icon(
                                                if (prefs.grid) Icons.Default.ViewList
                                                else Icons.Default.GridView,
                                                null,
                                            )
                                        },
                                        onClick = {
                                            moreMenu = false
                                            vm.setGrid(!prefs.grid)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("تحديث") },
                                        leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                        onClick = {
                                            moreMenu = false
                                            vm.refresh()
                                        },
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("الصفحة الرئيسية") },
                                        leadingIcon = { Icon(Icons.Default.Home, null) },
                                        onClick = {
                                            moreMenu = false
                                            vm.goHome()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("جذر النظام /") },
                                        leadingIcon = { Icon(Icons.Default.Storage, null) },
                                        onClick = {
                                            moreMenu = false
                                            vm.goRoot()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("بيانات النظام /data") },
                                        leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                                        onClick = {
                                            moreMenu = false
                                            vm.load(File("/data"))
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("سلة المحذوفات") },
                                        leadingIcon = { Icon(Icons.Default.DeleteSweep, null) },
                                        onClick = {
                                            moreMenu = false
                                            vm.navigate(Screen.TRASH)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("الإعدادات") },
                                        leadingIcon = { Icon(Icons.Default.Settings, null) },
                                        onClick = {
                                            moreMenu = false
                                            vm.navigate(Screen.SETTINGS)
                                        },
                                    )
                                }
                            }
                        },
                    )
                }
            }
        },
        floatingActionButton = {
            val clip = ui.clipboard
            AnimatedVisibility(
                visible = clip != null && ui.selected.isEmpty(),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                ExtendedFloatingActionButton(
                    onClick = { vm.paste() },
                    icon = { Icon(Icons.Default.ContentPaste, null) },
                    text = { Text(if (clip?.mode == ClipMode.CUT) "نقل هنا" else "لصق هنا") },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (!searchActive) {
                Breadcrumbs(current = ui.currentDir) { dir ->
                    searchActive = false
                    vm.load(dir)
                }
            }
            if (ui.searching) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            val shown = ui.searchResults ?: ui.items
            when {
                ui.isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                shown.isEmpty() -> {
                    EmptyState(searching = ui.searchResults != null)
                }

                prefs.grid -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(104.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            top = 12.dp,
                            end = 12.dp,
                            bottom = 100.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        gridItems(items = shown, key = { it.path }) { item ->
                            FileTile(
                                modifier = Modifier.animateItem(),
                                item = item,
                                selected = item.path in ui.selected,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 100.dp),
                    ) {
                        listItems(items = shown, key = { it.path }) { item ->
                            FileRow(
                                modifier = Modifier.animateItem(),
                                item = item,
                                selected = item.path in ui.selected,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (newFolderDialog) {
        NameDialog(
            title = "مجلد جديد",
            initial = "",
            confirmLabel = "إنشاء",
            onDismiss = { newFolderDialog = false },
            onConfirm = { name ->
                newFolderDialog = false
                vm.newFolder(name)
            },
        )
    }

    renameTarget?.let { target ->
        NameDialog(
            title = "إعادة تسمية",
            initial = target.name,
            confirmLabel = "حفظ",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                vm.rename(target, name)
            },
        )
    }

    detailsTarget?.let { item ->
        DetailsDialog(item = item, onDismiss = { detailsTarget = null })
    }

    deleteTarget?.let { items ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("نقل إلى السلة") },
            text = { Text("سيتم نقل ${items.size} عنصر إلى سلة المحذوفات، ويمكنك استرجاعها لاحقًا.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    vm.deleteToTrash(items)
                }) {
                    Text("نقل")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("إلغاء") }
            },
        )
    }
}

@Composable
private fun Breadcrumbs(current: File, onNavigate: (File) -> Unit) {
    val segments = remember(current) {
        val list = ArrayList<File>()
        var cursor: File? = current.absoluteFile
        while (cursor != null) {
            list.add(0, cursor)
            cursor = cursor.parentFile
        }
        list
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEachIndexed { index, segment ->
            if (index > 0) {
                Text(
                    text = "/",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            val isLast = index == segments.lastIndex
            Text(
                text = segment.name.ifEmpty { "/" },
                style = MaterialTheme.typography.labelMedium,
                color = if (isLast) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onNavigate(segment) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun EmptyState(searching: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.FolderOpen,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (searching) "لا توجد نتائج مطابقة" else "هذا المجلد فارغ",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileTile(
    modifier: Modifier = Modifier,
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = iconFor(item),
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = iconTint(item),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = item.name,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    modifier: Modifier = Modifier,
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = iconFor(item),
                contentDescription = null,
                tint = iconTint(item),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = buildString {
                    append(if (item.isDirectory) "مجلد" else formatBytes(context, item.size))
                    append(" • ")
                    append(formatDate(item.lastModified))
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("الاسم") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (value.isNotBlank()) onConfirm(value.trim()) },
                enabled = value.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
private fun DetailsDialog(item: FileItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("معلومات") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DetailRow("الاسم", item.name)
                DetailRow("المسار", item.path)
                DetailRow(
                    "النوع",
                    if (item.isDirectory) "مجلد" else (mimeTypeOf(item.file) ?: "ملف"),
                )
                DetailRow(
                    "الحجم",
                    if (item.isDirectory) "—" else formatBytes(context, item.size),
                )
                DetailRow("آخر تعديل", formatDate(item.lastModified))
                DetailRow("مخفي", if (item.isHidden) "نعم" else "لا")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
