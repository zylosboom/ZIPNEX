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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.zipnex.app.ui.theme.ZipnexTheme
import kotlinx.coroutines.Dispatchers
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val preferences = getSharedPreferences("zipnex", Context.MODE_PRIVATE)
            var language by remember {
                mutableStateOf(preferences.getString("language", "en") ?: "en")
            }
            var darkMode by remember {
                mutableStateOf(preferences.getBoolean("dark", false))
            }
            ZipnexTheme(darkTheme = darkMode) {
                ZipnexApp(
                    language = language,
                    darkMode = darkMode,
                    onLanguageChange = {
                        language = it
                        preferences.edit().putString("language", it).apply()
                    },
                    onDarkModeChange = {
                        darkMode = it
                        preferences.edit().putBoolean("dark", it).apply()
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
    "dark" to mapOf("en" to "Dark mode", "ar" to "الوضع الداكن"),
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
    darkMode: Boolean,
    onLanguageChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit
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
    var files by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var searchText by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<DocumentFile>>(emptyList()) }
    var editorText by remember { mutableStateOf("") }
    var editorUri by remember { mutableStateOf<Uri?>(null) }
    var editorName by remember { mutableStateOf("") }
    var dialogName by remember { mutableStateOf<String?>(null) }
    var selectedFile by remember { mutableStateOf<DocumentFile?>(null) }
    var actionDialog by remember { mutableStateOf<String?>(null) }
    var actionText by remember { mutableStateOf("") }
    var apkInfo by remember { mutableStateOf("") }

    fun refresh() {
        val dir = currentDir
        if (dir == null) {
            files = emptyList()
            return
        }
        scope.launch {
            try {
                val listing = withContext(Dispatchers.IO) {
                    dir.listFiles().sortedWith(
                        compareBy<DocumentFile> { !it.isDirectory }
                            .thenBy { it.name.orEmpty().lowercase() }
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

    fun showToast(message: String) =
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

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
            try {
                val name = getDisplayName(context, uri) ?: "text"
                val text = openInputStream(context, uri)?.use {
                    it.bufferedReader().readText()
                } ?: ""
                editorUri = uri
                editorName = name
                editorText = text
                selectedTab = 2
            } catch (e: Exception) {
                showToast(e.message ?: "Cannot open file")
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
                            scope.launch(Dispatchers.IO) {
                                val text = openInputStream(context, file.uri)?.use {
                                    it.bufferedReader().readText()
                                } ?: ""
                                withContext(Dispatchers.Main) {
                                    editorUri = file.uri
                                    editorName = file.name ?: "text"
                                    editorText = text
                                    selectedTab = 2
                                }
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
                        searchText = query
                        val dir = currentDir
                        if (dir == null || query.isBlank()) {
                            searchResults = emptyList()
                        } else {
                            scope.launch(Dispatchers.IO) {
                                val results = searchFiles(context, dir, query)
                                withContext(Dispatchers.Main) { searchResults = results }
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
                            try {
                                openOutputStream(context, uri, truncate = true)?.use {
                                    it.writer().use { writer -> writer.write(editorText) }
                                }
                                showToast(tr(language, "save"))
                            } catch (e: Exception) {
                                showToast(e.message ?: "Cannot save")
                            }
                        }
                    }
                )

                3 -> SettingsScreen(
                    language = language,
                    darkMode = darkMode,
                    apkInfo = apkInfo,
                    onLanguageChange = onLanguageChange,
                    onDarkModeChange = onDarkModeChange,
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
    files: List<DocumentFile>,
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
                items(files, key = { it.uri.toString() }) { file ->
                    FileRow(file = file, onOpen = { onOpen(file) }, onLongPress = { onLongPress(file) })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(file: DocumentFile, onOpen: () -> Unit, onLongPress: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (file.isDirectory) Icons.Default.Folder
            else if (isTextFile(file.name)) Icons.Default.Description
            else if (file.name?.lowercase()?.endsWith(".zip") == true ||
                file.name?.lowercase()?.endsWith(".apk") == true
            ) Icons.Default.Archive
            else Icons.Default.InsertDriveFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(file.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (file.isDirectory) "Folder" else humanSize(file.length()),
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
    results: List<DocumentFile>,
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
                items(results, key = { it.uri.toString() }) { file ->
                    FileRow(file = file, onOpen = { onOpen(file) }, onLongPress = {})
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
    darkMode: Boolean,
    apkInfo: String,
    onLanguageChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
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
                Text(tr(language, "dark"))
                Switch(checked = darkMode, onCheckedChange = onDarkModeChange)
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

    fun openInputStream(context: Context, uri: Uri): InputStream? =
        if (uri.scheme == "file") {
            uri.path?.let(::FileInputStream)
        } else {
            context.contentResolver.openInputStream(uri)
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
    return null
}

fun isTextFile(name: String?): Boolean {
    val n = name?.lowercase() ?: return false
    return n.endsWith(".txt") || n.endsWith(".json") || n.endsWith(".xml") ||
        n.endsWith(".kt") || n.endsWith(".java") || n.endsWith(".js") ||
        n.endsWith(".html") || n.endsWith(".css") || n.endsWith(".md") ||
        n.endsWith(".smali") || n.endsWith(".properties") || n.endsWith(".gradle")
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

suspend fun searchFiles(context: Context, root: DocumentFile, query: String): List<DocumentFile> {
    val result = mutableListOf<DocumentFile>()
    val needle = query.lowercase(Locale.ROOT)

    fun walk(dir: DocumentFile) {
        if (result.size >= 500) return
        dir.listFiles().forEach { file ->
            if (result.size >= 500) return
            val name = file.name.orEmpty()
            var match = name.lowercase(Locale.ROOT).contains(needle)
            if (!match && isTextFile(name) && file.length() <= 2 * 1024 * 1024) {
                try {
                    val text = openInputStream(context, file.uri)?.bufferedReader()?.use {
                        it.readText()
                    }.orEmpty()
                    match = text.lowercase(Locale.ROOT).contains(needle)
                } catch (_: Exception) {
                }
            }
            if (match) result.add(file)
            if (file.isDirectory) walk(file)
        }
    }
    walk(root)
    return result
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
    return try {
        openInputStream(context, archive.uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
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
                                zip.copyTo(buffered)
                            }
                        }
                    }
                    count++
                }
            }
        }
        "Extracted $count entries"
    } catch (e: Exception) {
        e.message ?: "Extraction failed"
    }
}
