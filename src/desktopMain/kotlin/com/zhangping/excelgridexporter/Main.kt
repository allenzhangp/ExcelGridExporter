package com.zhangping.excelgridexporter

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.zhangping.excelgridexporter.template.EditableTemplateDocument
import com.zhangping.excelgridexporter.template.EditableTemplateSheet
import com.zhangping.excelgridexporter.template.EnterpriseInfo
import com.zhangping.excelgridexporter.template.EquipmentRow
import com.zhangping.excelgridexporter.template.ExcelTemplateReader
import com.zhangping.excelgridexporter.template.TemplateComment
import com.zhangping.excelgridexporter.template.WordExporter
import com.zhangping.excelgridexporter.template.WordTemplateReader
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = Strings.appTitle,
    ) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) {
                App()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App() {
    var tabIndex by remember { mutableStateOf(0) } // 0: Excel信息  1: 企业基本信息  2: 模版批注

    var dialogMessage by remember { mutableStateOf<String?>(null) }

    // 导入的模版 Word 批注（用于「模版批注」Tab）
    var templateComments by remember { mutableStateOf<List<TemplateComment>>(emptyList()) }
    var templateDocPath by remember { mutableStateOf<String?>(null) }
    var isImportingTemplate by remember { mutableStateOf(false) }

    // 企业基本信息（单一对象便于扩展）
    var enterpriseInfo by remember { mutableStateOf(EnterpriseInfo()) }
    var wordTemplatePath by remember { mutableStateOf<String?>(null) }

    // Excel 导入与展示（导出 Word 依赖这里的导入结果）
    var importedDoc by remember { mutableStateOf<EditableTemplateDocument?>(null) }
    var selectedSheetIndex by remember { mutableStateOf(0) }
    var isImportingExcel by remember { mutableStateOf(false) }
    var isExportingWord by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    when (tabIndex) {
                        0 -> Strings.topBarTitleExcel
                        1 -> Strings.topBarTitleEnterprise
                        else -> Strings.tabTemplateComments
                    },
                )
            },
            scrollBehavior = androidx.compose.material3.TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
            actions = {
                Button(
                    onClick = { showClearConfirmDialog = true },
                    enabled = !isImportingExcel && !isExportingWord,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(Strings.btnClearData)
                }

                Button(
                    onClick = {
                        val input = pickWordTemplateFile() ?: return@Button
                        isImportingTemplate = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching { WordTemplateReader.readComments(input) }
                            }
                            result.onSuccess { list ->
                                templateComments = list
                                templateDocPath = input.absolutePath
                                dialogMessage = Strings.msgImportSuccess(input.absolutePath)
                            }.onFailure { e ->
                                dialogMessage = Strings.msgImportFailure(e.message ?: e::class.java.name)
                            }
                            isImportingTemplate = false
                        }
                    },
                    enabled = !isImportingExcel && !isExportingWord,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(if (isImportingTemplate) Strings.btnImporting else Strings.btnImportWordTemplate)
                }

                Button(
                    onClick = {
                        val input = pickInputXlsxFile() ?: return@Button
                        isImportingExcel = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val parsed = ExcelTemplateReader.readXlsx(input)
                                    EditableTemplateDocument(
                                        sourceFile = parsed.sourceFile,
                                        sheets = parsed.sheets,
                                    )
                                }
                            }
                            result.onSuccess { doc ->
                                importedDoc = doc
                                selectedSheetIndex = 0
                                dialogMessage = Strings.msgImportSuccess(input.absolutePath)
                            }.onFailure { e ->
                                dialogMessage = Strings.msgImportFailure(e.message ?: e::class.java.name)
                            }
                            isImportingExcel = false
                        }
                    },
                    enabled = !isImportingExcel && !isExportingWord,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(if (isImportingExcel) Strings.btnImporting else Strings.btnImportExcel)
                }

                Button(
                    onClick = {
                        val doc = importedDoc
                        if (doc == null || doc.sheets.isEmpty()) {
                            dialogMessage = Strings.msgExportNeedExcel
                            return@Button
                        }
                        if (enterpriseInfo.companyName.isBlank() || enterpriseInfo.companyIntro.isBlank()) {
                            dialogMessage = Strings.msgExportNeedEnterprise
                            return@Button
                        }

                        val out = pickOutputDocxFile(defaultName = defaultWordName()) ?: return@Button
                        val assetsDir = File(out.parentFile, out.nameWithoutExtension + "_assets")

                        isExportingWord = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    WordExporter.exportDocx(
                                        document = doc,
                                        enterpriseInfo = enterpriseInfo,
                                        outputFile = out,
                                        assetsDir = assetsDir,
                                    )
                                }
                            }
                            result.onSuccess {
                                dialogMessage = Strings.msgExportSuccess(out.absolutePath, assetsDir.absolutePath)
                            }.onFailure { e ->
                                dialogMessage = Strings.msgExportFailure(e.message ?: e::class.java.name)
                            }
                            isExportingWord = false
                        }
                    },
                    enabled = importedDoc != null && !isImportingExcel && !isExportingWord,
                    modifier = Modifier.padding(end = 12.dp),
                ) {
                    Text(if (isExportingWord) Strings.btnExporting else Strings.btnExportWord)
                }
            },
        )

        HorizontalDivider()

        PrimaryTabRow(selectedTabIndex = tabIndex) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = { Text(Strings.tabExcel) },
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = { Text(Strings.tabEnterprise) },
            )
            Tab(
                selected = tabIndex == 2,
                onClick = { tabIndex = 2 },
                text = { Text(Strings.tabTemplateComments) },
            )
        }

        when (tabIndex) {
            0 -> {
                ExcelInfoContent(
                    document = importedDoc,
                    selectedSheetIndex = selectedSheetIndex,
                    onSelectSheet = { selectedSheetIndex = it },
                )
            }
            1 -> {
                EnterpriseInfoContent(
                    enterpriseInfo = enterpriseInfo,
                    onEnterpriseInfoChange = { enterpriseInfo = it },
                    wordTemplatePath = wordTemplatePath,
                    onWordTemplatePathChange = { wordTemplatePath = it },
                )
            }
            else -> {
                TemplateCommentsContent(
                    comments = templateComments,
                    sourcePath = templateDocPath,
                )
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text(Strings.dialogTitleConfirmClear) },
            text = {
                Text(
                    when (tabIndex) {
                        0 -> Strings.dialogConfirmClearExcel
                        1 -> Strings.dialogConfirmClearEnterprise
                        else -> Strings.dialogConfirmClearTemplateComments
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (tabIndex) {
                            0 -> {
                                importedDoc = null
                                selectedSheetIndex = 0
                                dialogMessage = Strings.msgClearedExcel
                            }
                            1 -> {
                                enterpriseInfo = EnterpriseInfo()
                                wordTemplatePath = null
                                dialogMessage = Strings.msgClearedEnterprise
                            }
                            else -> {
                                templateComments = emptyList()
                                templateDocPath = null
                                dialogMessage = Strings.msgClearedTemplateComments
                            }
                        }
                        showClearConfirmDialog = false
                    },
                ) {
                    Text(Strings.btnConfirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text(Strings.btnCancel)
                }
            },
        )
    }

    if (dialogMessage != null) {
        AlertDialog(
            onDismissRequest = { dialogMessage = null },
            confirmButton = {
                TextButton(onClick = { dialogMessage = null }) {
                    Text(Strings.btnOk)
                }
            },
            title = { Text(Strings.dialogTitleHint) },
            text = { Text(dialogMessage.orEmpty()) },
        )
    }
}

private fun pickInputXlsxFile(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserOpenExcel
        fileFilter = FileNameExtensionFilter(Strings.fileChooserExcelFilterDesc, "xlsx")
    }
    val result = chooser.showOpenDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null
    val selected = chooser.selectedFile ?: return null
    return selected
}

private fun pickWordTemplateFile(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserOpenWordTemplate
        fileFilter = FileNameExtensionFilter(Strings.fileChooserWordTemplateFilterDesc, "docx")
    }
    val result = chooser.showOpenDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile
}

private fun pickOutputDocxFile(defaultName: String): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserSaveWord
        fileFilter = FileNameExtensionFilter(Strings.fileChooserWordFilterDesc, "docx")
        selectedFile = File(defaultName)
    }
    val result = chooser.showSaveDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null

    val selected = chooser.selectedFile ?: return null
    return if (selected.name.endsWith(".docx", ignoreCase = true)) {
        selected
    } else {
        File(selected.parentFile, selected.name + ".docx")
    }
}

private fun defaultWordName(): String {
    val ts = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now())
    return Strings.defaultWordFileName(ts)
}

