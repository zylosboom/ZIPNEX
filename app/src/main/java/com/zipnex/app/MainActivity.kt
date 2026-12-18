package com.zipnex.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.zipnex.app.ui.theme.ZipnexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.CharacterIterator
import java.text.StringCharacterIterator
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class FileItem(
    val document: DocumentFile,
    val name: String,
    val isDirectory: Boolean,
    val size: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val preferences = getSharedPreferences("zipnex", Context.MODE_PRIVATE)
            var language by remember {
                mutableStateOf(preferences.getString("language", "en") ?: "en")
            }
            var themeMode by remember {
                mutableStateOf(preferences.getString("theme_mode", "system") ?: "system")
            }
            val darkMode = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                window.statusBarColor = if (darkMode) android.graphics.Color.rgb(13, 10, 20) else android.graphics.Color.rgb(248, 245, 252)
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !darkMode
            }
            ZipnexTheme(darkTheme = darkMode) {
                ZipnexApp(
                    language = language,
                    themeMode = themeMode,
                    onLanguageChange = {
                        language = it
                        preferences.edit().putString("language", it).apply()
                    },
                    onThemeModeChange = {
                        themeMode = it
                        preferences.edit().putString("theme_mode", it).apply()
                    }
                )
            }
        }
    }
}

private val labels = mapOf(
    "files" to mapOf("en" to "Files", "ar" to "الملفات"),
    "search" to mapOf("en" to "Search", "ar" to "البحث"),
    "editor" to mapOf("en" to "Editor", "ar" to "المحرر"),
    "settings" to mapOf("en" to "Settings", "ar" to "الإعدادات"),
    "chooseFolder" to mapOf("en" to "Choose a folder", "ar" to "اختر مجلداً"),
    "chooseFolderHint" to mapOf("en" to "Grant ZIPNEX storage access. On Android 11+, confirm “Allow access to manage all files” in Settings.", "ar" to "امنح ZIPNEX صلاحية التخزين. في أندرويد 11 أو أحدث، أكّد «السماح بإدارة جميع الملفات» من الإعدادات."),
    "openFolder" to mapOf("en" to "Choose folder", "ar" to "اختيار مجلد"),
    "grantAccess" to mapOf("en" to "Allow file access", "ar" to "السماح بالوصول للملفات"),
    "storageAccess" to mapOf("en" to "File access", "ar" to "الوصول للملفات"),
    "newFolder" to mapOf("en" to "New folder", "ar" to "مجلد جديد"),
    "extract" to mapOf("en" to "Extract", "ar" to "فك الضغط"),
    "copy" to mapOf("en" to "Copy", "ar" to "نسخ"),
    "move" to mapOf("en" to "Move", "ar" to "نقل"),
    "delete" to mapOf("en" to "Delete", "ar" to "حذف"),
    "rename" to mapOf("en" to "Rename", "ar" to "إعادة تسمية"),
    "cancel" to mapOf("en" to "Cancel", "ar" to "إلغاء"),
    "create" to mapOf("en" to "Create", "ar" to "إنشاء"),
    "save" to mapOf("en" to "Save", "ar" to "حفظ"),
    "open" to mapOf("en" to "Open", "ar" to "فتح"),
    "language" to mapOf("en" to "Language", "ar" to "اللغة"),
    "dark" to mapOf("en" to "Appearance", "ar" to "المظهر"),
    "themeSystem" to mapOf("en" to "System", "ar" to "حسب النظام"),
    "themeLight" to mapOf("en" to "Light", "ar" to "فاتح"),
    "themeDark" to mapOf("en" to "Dark", "ar" to "داكن"),
    "newText" to mapOf("en" to "New text", "ar" to "ملف نصي جديد"),
    "emptyFolder" to mapOf("en" to "This folder is empty", "ar" to "هذا المجلد فارغ"),
    "accessError" to mapOf("en" to "File access is unavailable. Grant access in Android Settings.", "ar" to "الوصول للملفات غير متاح. امنح الصلاحية من إعدادات أندرويد."),
    "searchHint" to mapOf("en" to "Search names and text", "ar" to "ابحث في الأسماء والنصوص"),
    "noResults" to mapOf("en" to "No results", "ar" to "لا توجد نتائج"),
    "textEditor" to mapOf("en" to "Text editor", "ar" to "محرر النصوص"),
    "openText" to mapOf("en" to "Open text file", "ar" to "فتح ملف نصي"),
    "saveText" to mapOf("en" to "Save text", "ar" to "حفظ النص"),
    "apkTools" to mapOf("en" to "Archive / APK tools", "ar" to "أدوات الأرشفة / التطبيقات"),
    "inspectZip" to mapOf("en" to "Inspect APK or ZIP", "ar" to "فحص APK أو ZIP"),
    "entries" to mapOf("en" to "entries", "ar" to "عنصر"),
)

fun tr(language: String, key: String): String =
    labels[key]?.get(language) ?: labels[key]?.get("en") ?: key

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ZipnexApp(
    language: String,
    themeMode: String,
    onLanguageChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    val hasAllFilesAccess = {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
    }
    var allFilesAccess by remember { mutableStateOf(hasAllFilesAccess()) }
    val savedTreeUri = remember {
        context.getSharedPreferences("zipnex", Context.MODE_PRIVATE)
            .getString("tree_uri", null)?.let(Uri::parse)
    }
    var currentDir by remember {
        mutableStateOf(
            when {
                allFilesAccess -> DocumentFile.fromFile(Environment.getExternalStorageDirectory())
                savedTreeUri != null -> DocumentFile.fromTreeUri(context, savedTreeUri)
                else -> null
            }
        )
    }
    var files by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var searchText by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var searchGeneration by remember { mutableIntStateOf(0) }
    var editorText by remember { mutableStateOf("") }
    var editorUri by remember { mutableStateOf<Uri?>(null) }
    var editorName by remember { mutableStateOf("") }
    var dialogName by remember { mutableStateOf<String?>(null) }
    var selectedFile by remember { mutableStateOf<DocumentFile?>(null) }
    var actionDialog by remember { mutableStateOf<String?>(null) }
    var actionText by remember { mutableStateOf("") }
    var apkInfo by remember { mutableStateOf("") }

    fun showToast(message: String) =
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun refresh() {
        val dir = currentDir
        if (dir == null) {
            files = emptyList()
            return
        }
        scope.launch {
            try {
                val listing = withContext(Dispatchers.IO) {
                    dir.listFiles().map { document ->
                        val folder = document.isDirectory
                        FileItem(
                            document = document,
                            name = document.name.orEmpty(),
                            isDirectory = folder,
                            size = if (folder) 0L else document.length()
                        )
                    }.sortedWith(
                        compareBy<FileItem> { !it.isDirectory }
                            .thenBy { it.name.lowercase(Locale.ROOT) }
                    )
                }
                if (currentDir?.uri == dir.uri) files = listing
            } catch (_: SecurityException) {
                if (currentDir?.uri == dir.uri) {
                    files = emptyList()
                    showToast(tr(language, "accessError"))
                }
            }
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            context.getSharedPreferences("zipnex", Context.MODE_PRIVATE)
                .edit().putString("tree_uri", uri.toString()).apply()
            currentDir = DocumentFile.fromTreeUri(context, uri)
        }
    }

    val storageSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        allFilesAccess = hasAllFilesAccess()
        if (allFilesAccess) {
            currentDir = DocumentFile.fromFile(Environment.getExternalStorageDirectory())
        } else if (currentDir?.uri?.scheme == "file") {
            currentDir = savedTreeUri?.let { DocumentFile.fromTreeUri(context, it) }
        }
    }

    fun requestFileAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appSettings = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            try {
                storageSettingsLauncher.launch(appSettings)
            } catch (_: android.content.ActivityNotFoundException) {
                storageSettingsLauncher.launch(
                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                )
            }
        } else {
            folderLauncher.launch(null)
        }
    }

    val moveDestinationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val destination = DocumentFile.fromTreeUri(context, uri)
            val file = selectedFile
            if (destination != null && file != null) {
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        copyDocument(context, file, destination) && file.delete()
                    }
                    withContext(Dispatchers.Main) {
                        refresh()
                        actionDialog = null
                        showToast(if (ok) tr(language, "move") else "Move failed")
                    }
                }
            }
        }
    }

    val textOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        (getDisplayName(context, uri) ?: "text") to readTextLimited(context, uri)
                    }
                }
                result.onSuccess { (name, text) ->
                    editorUri = uri
                    editorName = name
                    editorText = text
                    selectedTab = 2
                }.onFailure { e -> showToast(e.message ?: "Cannot open file") }
            }
        }
    }

    val apkInspectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                var count = 0
                try {
                    openInputStream(context, uri)?.use { input ->
                        ZipInputStream(input).use { zip ->
                            while (zip.nextEntry != null) count++
                        }
                    }
                    withContext(Dispatchers.Main) {
                        apkInfo = "$count ${tr(language, "entries")}"
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        apkInfo = e.message ?: "Invalid archive"
                    }
                }
            }
        }
    }

    LaunchedEffect(currentDir?.uri) {
        refresh()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.zipnex_logo),
                            contentDescription = null,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("ZIPNEX", style = MaterialTheme.typography.titleLarge)
                            if (selectedTab == 0) {
                                Text(
                                    currentDir?.name ?: tr(language, "chooseFolder"),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (selectedTab == 0 && currentDir != null) {
                        IconButton(onClick = { folderLauncher.launch(null) }) {
                            Icon(Icons.Default.FolderOpen, contentDescription = tr(language, "openFolder"))
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                listOf(
                    Triple(0, Icons.Default.Folder, tr(language, "files")),
                    Triple(1, Icons.Default.Search, tr(language, "search")),
                    Triple(2, Icons.Default.EditNote, tr(language, "editor")),
                    Triple(3, Icons.Default.Settings, tr(language, "settings"))
                ).forEach { (index, icon, label) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 0 && currentDir != null) {
                FloatingActionButton(onClick = { dialogName = tr(language, "newFolder") }) {
                    Icon(Icons.Default.Add, contentDescription = tr(language, "newFolder"))
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> FilesScreen(
                    language = language,
                    currentDir = currentDir,
                    files = files,
                    onChooseFolder = { requestFileAccess() },
                    onRefresh = { refresh() },
                    onOpen = { file ->
                        if (file.isDirectory) {
                            currentDir = file
                        } else if (isTextFile(file.name)) {
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { readTextLimited(context, file.uri) }
                                }
                                result.onSuccess { text ->
                                    editorUri = file.uri
                                    editorName = file.name ?: "text"
                                    editorText = text
                                    selectedTab = 2
                                }.onFailure { e -> showToast(e.message ?: "Cannot open file") }
                            }
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(
                                        shareableUri(context, file.uri),
                                        mimeType(context, file.uri)
                                    )
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, tr(language, "open")))
                            } catch (e: Exception) {
                                showToast(e.message ?: "Cannot open file")
                            }
                        }
                    },
                    onLongPress = { file ->
                        selectedFile = file
                        actionDialog = "actions"
                    }
                )

                1 -> SearchScreen(
                    language = language,
                    query = searchText,
                    results = searchResults,
                    onQueryChange = { query ->
                        searchText = query.take(160)
                        searchGeneration++
                        val generation = searchGeneration
                        searchJob?.cancel()
                        val dir = currentDir
                        if (dir == null || query.isBlank()) {
                            searchResults = emptyList()
                        } else {
                            searchJob = scope.launch(Dispatchers.IO) {
                                delay(280)
                                val results = searchFiles(context, dir, query.take(160))
                                withContext(Dispatchers.Main) {
                                    if (generation == searchGeneration) searchResults = results
                                }
                            }
                        }
                    },
                    onOpen = { file ->
                        if (file.isDirectory) {
                            currentDir = file
                            selectedTab = 0
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(
                                        shareableUri(context, file.uri),
                                        mimeType(context, file.uri)
                                    )
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                showToast(e.message ?: "Cannot open file")
                            }
                        }
                    }
                )

                2 -> EditorScreen(
                    language = language,
                    name = editorName,
                    text = editorText,
                    onTextChange = { editorText = it },
                    onOpen = {
                        textOpenLauncher.launch(arrayOf("text/*", "application/json", "application/xml"))
                    },
                    onSave = {
                        val uri = editorUri
                        if (uri == null) {
                            showToast(tr(language, "openText"))
                        } else {
                            val content = editorText
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        openOutputStream(context, uri, truncate = true)?.use { output ->
                                            output.writer().use { writer -> writer.write(content) }
                                        } ?: error("Cannot write to this file")
                                    }
                                }
                                result.onSuccess { showToast(tr(language, "save")) }
                                    .onFailure { e -> showToast(e.message ?: "Cannot save") }
                            }
                        }
                    }
                )

                3 -> SettingsScreen(
                    language = language,
                    themeMode = themeMode,
                    apkInfo = apkInfo,
                    onLanguageChange = onLanguageChange,
                    onThemeModeChange = onThemeModeChange,
                    onInspect = { apkInspectLauncher.launch(arrayOf("application/*")) },
                    onStorageAccess = { requestFileAccess() }
                )
            }
        }
    }

    if (dialogName != null) {
        var value by remember(dialogName) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dialogName = null },
            title = { Text(dialogName ?: "") },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (value.isNotBlank()) {
                        currentDir?.createDirectory(value)
                        refresh()
                    }
                    dialogName = null
                }) { Text(tr(language, "create")) }
            },
            dismissButton = {
                TextButton(onClick = { dialogName = null }) { Text(tr(language, "cancel")) }
            }
        )
    }

    if (actionDialog == "actions" && selectedFile != null) {
        val file = selectedFile!!
        AlertDialog(
            onDismissRequest = { actionDialog = null },
            title = { Text(file.name ?: "") },
            text = {
                Column {
                    listOf(
                        tr(language, "rename") to "rename",
                        tr(language, "copy") to "copy",
                        tr(language, "move") to "move",
                        tr(language, "delete") to "delete",
                        tr(language, "extract") to "extract"
                    ).filter { (_, action) ->
                        action != "extract" || (file.name?.lowercase()?.endsWith(".zip") == true ||
                            file.name?.lowercase()?.endsWith(".apk") == true)
                    }.forEach { (label, action) ->
                        TextButton(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                actionDialog = action
                                actionText = if (action == "rename") file.name ?: "" else ""
                            }
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { actionDialog = null }) { Text(tr(language, "cancel")) }
            }
        )
    }

    if (actionDialog == "rename" && selectedFile != null) {
        AlertDialog(
            onDismissRequest = { actionDialog = null },
            title = { Text(tr(language, "rename")) },
            text = {
                OutlinedTextField(value = actionText, onValueChange = { actionText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedFile?.renameTo(actionText)
                    refresh()
                    actionDialog = null
                }) { Text(tr(language, "rename")) }
            },
            dismissButton = {
                TextButton(onClick = { actionDialog = null }) { Text(tr(language, "cancel")) }
            }
        )
    }

    if (actionDialog == "delete" && selectedFile != null) {
        AlertDialog(
            onDismissRequest = { actionDialog = null },
            title = { Text(tr(language, "delete")) },
            text = { Text(selectedFile?.name ?: "") },
            confirmButton = {
                TextButton(onClick = {
                    selectedFile?.delete()
                    refresh()
                    actionDialog = null
                }) { Text(tr(language, "delete")) }
            },
            dismissButton = {
                TextButton(onClick = { actionDialog = null }) { Text(tr(language, "cancel")) }
            }
        )
    }

    if (actionDialog == "copy" && selectedFile != null) {
        LaunchedEffect(actionDialog, selectedFile?.uri) {
            val dir = currentDir
            if (dir != null) {
                withContext(Dispatchers.IO) {
                    copyDocument(context, selectedFile!!, dir)
                }
                withContext(Dispatchers.Main) {
                    refresh()
                    actionDialog = null
                    showToast(tr(language, "copy"))
                }
            }
        }
    }

    if (actionDialog == "move" && selectedFile != null) {
        LaunchedEffect(actionDialog, selectedFile?.uri) {
            moveDestinationLauncher.launch(null)
            actionDialog = null
        }
    }

    if (actionDialog == "extract" && selectedFile != null) {
        val file = selectedFile!!
        LaunchedEffect(actionDialog, file.uri) {
            val result = withContext(Dispatchers.IO) {
                extractZip(context, file, currentDir!!)
            }
            actionDialog = null
            refresh()
            showToast(result)
        }
    }
}

@Composable
fun FilesScreen(
    language: String,
    currentDir: DocumentFile?,
    files: List<FileItem>,
    onChooseFolder: () -> Unit,
    onRefresh: () -> Unit,
    onOpen: (DocumentFile) -> Unit,
    onLongPress: (DocumentFile) -> Unit
) {
    if (currentDir == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.FolderSpecial, contentDescription = null, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(16.dp))
            Text(tr(language, "chooseFolder"), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(tr(language, "chooseFolderHint"), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            Button(onClick = onChooseFolder) { Text(tr(language, "grantAccess")) }
        }
    } else {
        if (files.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(tr(language, "emptyFolder"))
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(files, key = { it.document.uri.toString() }) { item ->
                    FileRow(item = item, onOpen = { onOpen(item.document) }, onLongPress = { onLongPress(item.document) })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(item: FileItem, onOpen: () -> Unit, onLongPress: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (item.isDirectory) Icons.Default.Folder
            else if (isTextFile(item.name)) Icons.Default.Description
            else if (item.name.lowercase().endsWith(".zip") ||
                item.name.lowercase().endsWith(".apk")
            ) Icons.Default.Archive
            else Icons.Default.InsertDriveFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (item.isDirectory) "Folder" else humanSize(item.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SearchScreen(
    language: String,
    query: String,
    results: List<FileItem>,
    onQueryChange: (String) -> Unit,
    onOpen: (DocumentFile) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text(tr(language, "searchHint")) },
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        if (query.isNotBlank() && results.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(tr(language, "noResults"))
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(results, key = { it.document.uri.toString() }) { item ->
                    FileRow(item = item, onOpen = { onOpen(item.document) }, onLongPress = {})
                }
            }
        }
    }
}

@Composable
fun EditorScreen(
    language: String,
    name: String,
    text: String,
    onTextChange: (String) -> Unit,
    onOpen: () -> Unit,
    onSave: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name.ifBlank { tr(language, "textEditor") },
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(onClick = onOpen) { Text(tr(language, "open")) }
            TextButton(onClick = onSave) { Text(tr(language, "save")) }
        }
        SelectionContainer(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxSize(),
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
            )
        }
    }
}

@Composable
fun SettingsScreen(
    language: String,
    themeMode: String,
    apkInfo: String,
    onLanguageChange: (String) -> Unit,
    onThemeModeChange: (String) -> Unit,
    onInspect: () -> Unit,
    onStorageAccess: () -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text(tr(language, "language"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row {
                FilterChip(
                    selected = language == "en",
                    onClick = { onLanguageChange("en") },
                    label = { Text("English") }
                )
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = language == "ar",
                    onClick = { onLanguageChange("ar") },
                    label = { Text("العربية") }
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(tr(language, "dark"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "system" to tr(language, "themeSystem"),
                            "light" to tr(language, "themeLight"),
                            "dark" to tr(language, "themeDark")
                        ).forEach { (value, label) ->
                            FilterChip(
                                selected = themeMode == value,
                                onClick = { onThemeModeChange(value) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(tr(language, "storageAccess"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onStorageAccess) { Text(tr(language, "grantAccess")) }
            Spacer(Modifier.height(24.dp))
            Text(tr(language, "apkTools"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onInspect) { Text(tr(language, "inspectZip")) }
            if (apkInfo.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(apkInfo)
            }
        }
    }
}

fun getDisplayName(context: Context, uri: Uri): String? {
    if (uri.scheme == "file") return uri.lastPathSegment
    context.contentResolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) return it.getString(0)
    }
    return null
}

fun openInputStream(context: Context, uri: Uri): InputStream? =
    if (uri.scheme == "file") {
        uri.path?.let(::FileInputStream)
    } else {
        context.contentResolver.openInputStream(uri)
    }

fun readTextLimited(context: Context, uri: Uri, maxChars: Int = 2 * 1024 * 1024): String {
    val input = openInputStream(context, uri) ?: error("Cannot open file")
    return input.bufferedReader().use { reader ->
        val output = StringBuilder(minOf(maxChars, 16 * 1024))
        val buffer = CharArray(8 * 1024)
        while (output.length < maxChars) {
            val count = reader.read(buffer, 0, minOf(buffer.size, maxChars - output.length))
            if (count < 0) break
            output.append(buffer, 0, count)
        }
        if (reader.read() != -1) error("Text file is larger than 2 MB")
        output.toString()
    }
}

fun openOutputStream(context: Context, uri: Uri, truncate: Boolean = true): OutputStream? =
    if (uri.scheme == "file") {
        uri.path?.let { FileOutputStream(it, !truncate) }
    } else {
        context.contentResolver.openOutputStream(uri, if (truncate) "wt" else "wa")
    }

fun shareableUri(context: Context, uri: Uri): Uri =
    if (uri.scheme == "file") {
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            File(requireNotNull(uri.path))
        )
    } else {
        uri
    }

fun mimeType(context: Context, uri: Uri): String =
    context.contentResolver.getType(uri)
        ?: MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase())
        ?: "*/*"

fun isTextFile(name: String?): Boolean {
    val n = name?.lowercase() ?: return false
    return n.endsWith(".txt") || n.endsWith(".json") || n.endsWith(".xml") ||
        n.endsWith(".kt") || n.endsWith(".java") || n.endsWith(".js") ||
        n.endsWith(".html") || n.endsWith(".css") || n.endsWith(".md") ||
        n.endsWith(".smali") || n.endsWith(".properties") || n.endsWith(".gradle") ||
        n.endsWith(".kts") || n.endsWith(".ini") || n.endsWith(".cfg") ||
        n.endsWith(".lua") || n.endsWith(".py") || n.endsWith(".sh") ||
        n.endsWith(".toml") || n.endsWith(".yaml") || n.endsWith(".yml")
}

fun humanSize(bytes: Long): String {
    var value = bytes
    val ci: CharacterIterator = StringCharacterIterator("kMGTPE")
    while (value >= 1024 && ci.index != 6) {
        value /= 1024
        ci.next()
    }
    return if (value < 1000) "$value ${ci.current()}B" else "$value ${ci.current()}B"
}

suspend fun searchFiles(context: Context, root: DocumentFile, query: String): List<FileItem> {
    val result = mutableListOf<DocumentFile>()
    val needle = query.lowercase(Locale.ROOT)
    val pending = ArrayDeque<Pair<DocumentFile, Int>>()
    pending.addLast(root to 0)
    var visited = 0
    var contentChecks = 0
    while (pending.isNotEmpty() && visited < 4_000 && result.size < 300) {
        currentCoroutineContext().ensureActive()
        val (dir, depth) = pending.removeLast()
        if (depth > 16) continue
        val children = try { dir.listFiles() } catch (_: Exception) { emptyArray() }
        for (file in children) {
            currentCoroutineContext().ensureActive()
            visited++
            if (visited % 64 == 0) delay(1)
            if (visited > 4_000 || result.size >= 300) break
            val name = file.name.orEmpty()
            var match = name.lowercase(Locale.ROOT).contains(needle)
            if (!match && contentChecks < 24 && isTextFile(name)) {
                contentChecks++
                try {
                    val text = readTextLimited(context, file.uri, maxChars = 64 * 1024)
                    match = text.lowercase(Locale.ROOT).contains(needle)
                } catch (_: Exception) { }
            }
            if (match) result.add(file)
            if (file.isDirectory && depth < 16) pending.addLast(file to depth + 1)
        }
    }
    return result.map { document ->
        val folder = document.isDirectory
        FileItem(document, document.name.orEmpty(), folder, if (folder) 0L else document.length())
    }
}

fun copyDocument(context: Context, source: DocumentFile, destination: DocumentFile): Boolean {
    return try {
        if (source.isDirectory) {
            val target = destination.createDirectory(source.name ?: "folder") ?: return false
            source.listFiles().forEach { copyDocument(context, it, target) }
        } else {
            val target = destination.createFile(
                context.contentResolver.getType(source.uri) ?: "application/octet-stream",
                source.name ?: "file"
            ) ?: return false
            openInputStream(context, source.uri)?.use { input ->
                openOutputStream(context, target.uri)?.use { output ->
                    input.copyTo(output)
                }
            }
        }
        true
    } catch (_: Exception) {
        false
    }
}

fun extractZip(context: Context, archive: DocumentFile, destination: DocumentFile): String {
    var count = 0
    var expandedBytes = 0L
    val maxEntries = 20_000
    val maxExpandedBytes = 512L * 1024 * 1024
    return try {
        openInputStream(context, archive.uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++count > maxEntries) return "Archive has too many entries"
                    val cleanName = entry.name.replace('\\', '/')
                        .split('/')
                        .filter { it.isNotBlank() && it != ".." }
                        .joinToString("/")
                    if (cleanName.isBlank()) continue
                    val parts = cleanName.split('/')
                    var parent = destination
                    parts.dropLast(1).forEach { part ->
                        parent = parent.findFile(part) ?: parent.createDirectory(part)
                        ?: return "Extraction failed"
                    }
                    if (entry.isDirectory) {
                        parent.findFile(parts.last()) ?: parent.createDirectory(parts.last())
                    } else {
                        val type = when {
                            cleanName.lowercase().endsWith(".txt") -> "text/plain"
                            cleanName.lowercase().endsWith(".json") -> "application/json"
                            cleanName.lowercase().endsWith(".xml") -> "application/xml"
                            else -> "application/octet-stream"
                        }
                        val file = parent.findFile(parts.last())
                            ?: parent.createFile(type, parts.last())
                            ?: continue
                        openOutputStream(context, file.uri)?.use { output ->
                            BufferedOutputStream(output).use { buffered ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val read = zip.read(buffer)
                                    if (read < 0) break
                                    expandedBytes += read
                                    if (expandedBytes > maxExpandedBytes) return "Archive expands beyond 512 MB safety limit"
                                    buffered.write(buffer, 0, read)
                                }
                            }
                        }
                    }
                }
            }
        }
        "Extracted $count entries"
    } catch (e: Exception) {
        e.message ?: "Extraction failed"
    }
}
