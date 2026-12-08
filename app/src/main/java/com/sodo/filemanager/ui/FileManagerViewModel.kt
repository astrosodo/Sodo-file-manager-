package com.sodo.filemanager.ui

import android.app.Application
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sodo.filemanager.data.Clip
import com.sodo.filemanager.data.ClipMode
import com.sodo.filemanager.data.FileItem
import com.sodo.filemanager.data.FileOps
import com.sodo.filemanager.data.FileRepository
import com.sodo.filemanager.data.RootShell
import com.sodo.filemanager.data.Screen
import com.sodo.filemanager.data.SettingsRepository
import com.sodo.filemanager.data.SortKey
import com.sodo.filemanager.data.TrashEntry
import com.sodo.filemanager.data.TrashRepository
import com.sodo.filemanager.data.ZipUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class UiState(
    val currentDir: File = File("/"),
    val items: List<FileItem> = emptyList(),
    val isLoading: Boolean = true,
    val selected: Set<String> = emptySet(),
    val clipboard: Clip? = null,
    val query: String = "",
    val searchResults: List<FileItem>? = null,
    val searching: Boolean = false,
    val message: String? = null,
)

class FileManagerViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = FileRepository()
    private val trashRepo = TrashRepository(app)
    private val settings = SettingsRepository(app)

    val prefs = settings.state

    var screen by mutableStateOf(Screen.BROWSER)
        private set

    var trashEntries by mutableStateOf<List<TrashEntry>>(emptyList())
        private set

    var rootGranted by mutableStateOf(false)
        private set

    private val homeDir: File = Environment.getExternalStorageDirectory() ?: File("/")

    private val _ui = MutableStateFlow(UiState(currentDir = homeDir))
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        load(homeDir)
        refreshTrash()

        if (prefs.value.rootEnabled) {
            viewModelScope.launch {
                val granted = withContext(Dispatchers.IO) { RootShell.request() }
                rootGranted = granted
                if (granted) refresh()
            }
        }
    }

    // ---------------------------------------------------------------- تنقل

    fun load(dir: File) {
        loadJob?.cancel()
        searchJob?.cancel()
        _ui.update {
            it.copy(
                currentDir = dir,
                isLoading = true,
                selected = emptySet(),
                query = "",
                searchResults = null,
                searching = false,
            )
        }
        val p = prefs.value
        val useRoot = rootGranted
        loadJob = viewModelScope.launch {
            val (items, denied) = withContext(Dispatchers.IO) {
                val listed = repo.list(dir, p.showHidden, p.sortKey, p.sortAsc, useRoot)
                listed to (listed.isEmpty() && !dir.canRead())
            }
            _ui.update { it.copy(items = items, isLoading = false) }
            if (denied && !useRoot) {
                showMessage("تعذر الوصول — فعّل وضع الروت من الإعدادات")
            }
        }
    }

    fun refresh() = load(_ui.value.currentDir)

    fun up() {
        _ui.value.currentDir.parentFile?.let { load(it) }
    }

    fun goHome() = load(homeDir)

    fun goRoot() = load(File("/"))

    fun navigate(target: Screen) {
        if (target == Screen.TRASH) refreshTrash()
        screen = target
    }

    // ---------------------------------------------------------------- تحديد

    fun toggleSelection(path: String) {
        _ui.update {
            val selection = it.selected.toMutableSet()
            if (!selection.add(path)) selection.remove(path)
            it.copy(selected = selection)
        }
    }

    fun clearSelection() = _ui.update { it.copy(selected = emptySet()) }

    fun selectAll() = _ui.update {
        it.copy(selected = displayItems(it).map { item -> item.path }.toSet())
    }

    fun selectedItems(): List<FileItem> {
        val state = _ui.value
        return displayItems(state).filter { it.path in state.selected }
    }

    private fun displayItems(state: UiState): List<FileItem> =
        state.searchResults ?: state.items

    // ---------------------------------------------------------------- حافظة

    fun copySelected() {
        val items = selectedItems()
        if (items.isEmpty()) return
        _ui.update {
            it.copy(
                clipboard = Clip(ClipMode.COPY, items.map { item -> item.path }),
                selected = emptySet(),
                message = "تم نسخ ${items.size} عنصر",
            )
        }
    }

    fun cutSelected() {
        val items = selectedItems()
        if (items.isEmpty()) return
        _ui.update {
            it.copy(
                clipboard = Clip(ClipMode.CUT, items.map { item -> item.path }),
                selected = emptySet(),
                message = "تم قص ${items.size} عنصر",
            )
        }
    }

    fun clearClipboard() = _ui.update { it.copy(clipboard = null) }

    fun paste(dest: File = _ui.value.currentDir) {
        val clip = _ui.value.clipboard ?: return
        viewModelScope.launch {
            val failures = withContext(Dispatchers.IO) {
                var errors = 0
                clip.paths.forEach { path ->
                    val src = File(path)
                    if (!src.exists() && !(RootShell.isGranted() && RootShell.exists(src.path))) {
                        errors++
                        return@forEach
                    }
                    runCatching {
                        when (clip.mode) {
                            ClipMode.COPY -> repo.copyInto(src, dest)
                            ClipMode.CUT -> repo.moveInto(src, dest)
                        }
                    }.recoverCatching { error ->
                        if (!RootShell.isGranted()) throw error
                        if (!RootShell.exists(dest.path)) RootShell.mkdir(dest.path)
                        val target = uniqueRootChild(dest, src.name)
                        val ok = when (clip.mode) {
                            ClipMode.COPY -> RootShell.copy(src.path, target.path)
                            ClipMode.CUT -> RootShell.move(src.path, target.path)
                        }
                        if (!ok) throw IOException("فشلت العملية")
                        target
                    }.onFailure { errors++ }
                }
                errors
            }
            _ui.update { it.copy(clipboard = null) }
            showMessage(if (failures == 0) "تمت العملية بنجاح" else "فشل $failures عنصر")
            refresh()
        }
    }

    private fun uniqueRootChild(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!RootShell.exists(candidate.path)) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var i = 1
        while (true) {
            val newName = if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext"
            candidate = File(dir, newName)
            if (!RootShell.exists(candidate.path)) return candidate
            i++
        }
    }

    // ---------------------------------------------------------------- عمليات

    fun deleteToTrash(items: List<FileItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val failures = withContext(Dispatchers.IO) {
                var errors = 0
                items.forEach { item ->
                    runCatching { trashRepo.put(item.file, item.isDirectory) }
                        .onFailure { errors++ }
                }
                errors
            }
            refreshTrash()
            _ui.update { it.copy(selected = emptySet()) }
            showMessage(if (failures == 0) "تم النقل إلى السلة" else "فشل $failures عنصر")
            refresh()
        }
    }

    fun rename(item: FileItem, newName: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repo.rename(item.file, newName) }.recoverCatching { error ->
                    if (!RootShell.isGranted()) throw error
                    val target = File(item.file.parentFile, newName.trim())
                    if (RootShell.exists(target.path)) throw IOException("يوجد عنصر بهذا الاسم")
                    if (!RootShell.move(item.file.path, target.path)) {
                        throw IOException("تعذرت إعادة التسمية")
                    }
                    target
                }
            }
            showMessage(result.fold(
                onSuccess = { "تمت إعادة التسمية" },
                onFailure = { it.message ?: "تعذرت إعادة التسمية" },
            ))
            refresh()
        }
    }

    fun newFolder(name: String) {
        viewModelScope.launch {
            val dir = _ui.value.currentDir
            val result = withContext(Dispatchers.IO) {
                runCatching { repo.createFolder(dir, name) }.recoverCatching { error ->
                    if (!RootShell.isGranted()) throw error
                    val target = File(dir, name.trim())
                    if (!RootShell.mkdir(target.path)) throw IOException("تعذر إنشاء المجلد")
                    target
                }
            }
            showMessage(result.fold(
                onSuccess = { "تم إنشاء المجلد" },
                onFailure = { it.message ?: "تعذر إنشاء المجلد" },
            ))
            refresh()
        }
    }

    fun zipSelected() {
        val items = selectedItems()
        if (items.isEmpty()) return
        if (items.any { !it.file.canRead() }) {
            showMessage("ضغط ملفات النظام غير مدعوم — انسخها أولًا")
            return
        }
        val current = _ui.value.currentDir
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val baseName = if (items.size == 1) {
                        items.first().name.substringBeforeLast('.')
                    } else {
                        "archive"
                    }
                    val dest = FileOps.uniqueChild(current, "$baseName.zip")
                    ZipUtils.zip(items.map { it.file }, dest)
                }
            }
            result.onFailure { showMessage(it.message ?: "تعذر الضغط") }
                .onSuccess { showMessage("تم إنشاء الملف المضغوط") }
            _ui.update { it.copy(selected = emptySet()) }
            refresh()
        }
    }

    fun unzipSelected() {
        val item = selectedItems().singleOrNull() ?: return
        if (item.isDirectory || !item.name.endsWith(".zip", ignoreCase = true)) {
            showMessage("اختر ملف ZIP واحدًا")
            return
        }
        if (!item.file.canRead()) {
            showMessage("فك ضغط ملفات النظام غير مدعوم")
            return
        }
        val parent = item.file.parentFile ?: _ui.value.currentDir
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val name = item.name.substringBeforeLast('.')
                    val dest = FileOps.uniqueChild(parent, name)
                    ZipUtils.unzip(item.file, dest)
                }
            }
            result.onFailure { showMessage(it.message ?: "تعذر فك الضغط") }
                .onSuccess { showMessage("تم فك الضغط") }
            _ui.update { it.copy(selected = emptySet()) }
            refresh()
        }
    }

    /** ينسخ ملفًا محميًا إلى الكاش كي يستطيع تطبيق آخر فتحه. */
    suspend fun copyToCache(item: FileItem): File? = withContext(Dispatchers.IO) {
        if (!RootShell.isGranted()) return@withContext null
        RootShell.copyToCache(item.file, getApplication<Application>().cacheDir)
    }

    // ---------------------------------------------------------------- بحث

    fun setQuery(query: String) {
        searchJob?.cancel()
        _ui.update { it.copy(query = query) }

        if (query.isBlank()) {
            _ui.update { it.copy(searchResults = null, searching = false) }
            return
        }

        searchJob = viewModelScope.launch {
            delay(300)
            _ui.update { it.copy(searching = true) }
            val root = _ui.value.currentDir
            val results = withContext(Dispatchers.IO) {
                repo.search(root, query, prefs.value.showHidden)
            }
            _ui.update { it.copy(searchResults = results, searching = false) }
        }
    }

    fun clearQuery() {
        searchJob?.cancel()
        _ui.update { it.copy(query = "", searchResults = null, searching = false) }
    }

    // ---------------------------------------------------------------- إعدادات

    fun setShowHidden(value: Boolean) {
        settings.update { it.copy(showHidden = value) }
        refresh()
    }

    fun setGrid(value: Boolean) = settings.update { it.copy(grid = value) }

    fun setSort(key: SortKey) {
        settings.update { prefs ->
            if (prefs.sortKey == key) prefs.copy(sortAsc = !prefs.sortAsc)
            else prefs.copy(sortKey = key, sortAsc = true)
        }
        refresh()
    }

    fun setDarkTheme(value: Boolean?) = settings.update { it.copy(darkTheme = value) }

    fun setSeedColor(color: Long) = settings.update { it.copy(seedColor = color) }

    fun setRootEnabled(enabled: Boolean) {
        if (!enabled) {
            RootShell.reset()
            rootGranted = false
            settings.update { it.copy(rootEnabled = false) }
            showMessage("تم تعطيل وضع الروت")
            return
        }

        viewModelScope.launch {
            val granted = withContext(Dispatchers.IO) { RootShell.request() }
            rootGranted = granted
            settings.update { it.copy(rootEnabled = granted) }
            showMessage(if (granted) "تم منح صلاحية الروت" else "لم تُمنح صلاحية الروت")
            refresh()
        }
    }

    // ---------------------------------------------------------------- السلة

    fun refreshTrash() {
        trashEntries = trashRepo.entries()
    }

    fun restore(entry: TrashEntry) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { trashRepo.restore(entry) } }
            showMessage(result.fold(
                onSuccess = { "تم الاسترجاع إلى ${it.parent ?: ""}" },
                onFailure = { it.message ?: "تعذر الاسترجاع" },
            ))
            refreshTrash()
            refresh()
        }
    }

    fun deletePermanently(entry: TrashEntry) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { trashRepo.removePermanently(entry) } }
            refreshTrash()
            showMessage("تم الحذف نهائيًا")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { trashRepo.clear() } }
            refreshTrash()
            showMessage("تم إفراغ السلة")
        }
    }

    // ---------------------------------------------------------------- رسائل

    fun showMessage(text: String) = _ui.update { it.copy(message = text) }

    fun clearMessage() = _ui.update { it.copy(message = null) }
}
