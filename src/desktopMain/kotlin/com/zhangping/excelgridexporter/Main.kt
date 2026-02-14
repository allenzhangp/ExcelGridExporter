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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Surface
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
import com.zhangping.excelgridexporter.template.ExcelTemplateReader
import com.zhangping.excelgridexporter.template.WordExporter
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
    var tabIndex by remember { mutableStateOf(0) } // 0: Excel信息  1: 企业基本信息

    var dialogMessage by remember { mutableStateOf<String?>(null) }

    // 企业基本信息（单一对象便于扩展）
    var enterpriseInfo by remember { mutableStateOf(EnterpriseInfo()) }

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
                        else -> Strings.topBarTitleEnterprise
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
                        if (enterpriseInfo.name.isBlank() || enterpriseInfo.basicInfo.isBlank()) {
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
        }

        when (tabIndex) {
            0 -> {
                ExcelInfoContent(
                    document = importedDoc,
                    selectedSheetIndex = selectedSheetIndex,
                    onSelectSheet = { selectedSheetIndex = it },
                )
            }

            else -> {
                EnterpriseInfoContent(
                    enterpriseInfo = enterpriseInfo,
                    onEnterpriseInfoChange = { enterpriseInfo = it },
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
                        else -> Strings.dialogConfirmClearEnterprise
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
                            else -> {
                                enterpriseInfo = EnterpriseInfo()
                                dialogMessage = Strings.msgClearedEnterprise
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

@Composable
private fun EnterpriseInfoContent(
    enterpriseInfo: EnterpriseInfo,
    onEnterpriseInfoChange: (EnterpriseInfo) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(Strings.enterpriseHint, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                Strings.enterpriseLabelName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = enterpriseInfo.name,
                onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(name = it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        Strings.cellPlaceholderEmpty,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                },
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                Strings.enterpriseLabelBasicInfo,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = enterpriseInfo.basicInfo,
                onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(basicInfo = it)) },
                modifier = Modifier.fillMaxWidth().height(220.dp),
                singleLine = false,
                placeholder = {
                    Text(
                        Strings.cellPlaceholderEmpty,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                },
            )
        }
    }
}

@Composable
private fun ExcelInfoContent(
    document: EditableTemplateDocument?,
    selectedSheetIndex: Int,
    onSelectSheet: (Int) -> Unit,
) {
    if (document == null) {
        Box(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(Strings.excelInfoEmptyHint)
        }
        return
    }

    val sheet = document.sheets.getOrNull(selectedSheetIndex)
    if (sheet == null) {
        Box(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(Strings.excelInfoNoSheet)
        }
        return
    }

    val horizontalScrollState = rememberScrollState()
    val sheetListState = rememberLazyListState()
    val rowListState = rememberLazyListState()

    Row(
        modifier = Modifier.fillMaxSize().padding(12.dp),
    ) {
        // 左侧：sheet 列表
        Column(
            modifier = Modifier.width(240.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Text(
                text = Strings.excelInfoSheetsTitle(document.sheets.size),
                modifier = Modifier.padding(12.dp),
                fontWeight = FontWeight.SemiBold,
            )
            HorizontalDivider()
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = sheetListState,
                ) {
                    itemsIndexed(items = document.sheets, key = { _, s -> s.name }) { idx, s ->
                        val selected = idx == selectedSheetIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectSheet(idx) }
                                .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = s.name,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }

                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(sheetListState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(Modifier.fillMaxSize()) {
            Text(
                text = Strings.excelInfoCurrentSheet(sheet.name, sheet.columns.size, sheet.rows.size, sheet.images.size),
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            SheetTableEditor(
                sheet = sheet,
                horizontalScrollState = horizontalScrollState,
                rowListState = rowListState,
            )
        }
    }
}

@Composable
private fun SheetTableEditor(
    sheet: EditableTemplateSheet,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
    rowListState: LazyListState,
) {
    if (sheet.columns.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(Strings.excelInfoNoTableData)
        }
        return
    }

    // 可编辑表头
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(horizontalScrollState)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        sheet.columns.forEachIndexed { colIndex, _ ->
            Column(
                modifier = Modifier.width(180.dp).padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    Strings.excelInfoColumnLabel(colIndex),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = sheet.columns[colIndex],
                    onValueChange = { sheet.columns[colIndex] = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            Strings.cellPlaceholderEmpty,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    },
                )
            }
        }
    }

    Spacer(Modifier.height(8.dp))

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = rowListState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = sheet.rows, key = { it.id }) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(horizontalScrollState)
                            .background(Color(0xFFF8F9FB))
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        repeat(sheet.columns.size) { colIndex ->
                            Column(
                                modifier = Modifier.width(180.dp).padding(horizontal = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    sheet.columns[colIndex],
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = row.values.getOrNull(colIndex).orEmpty(),
                                    onValueChange = { new ->
                                        row.ensureSize(sheet.columns.size)
                                        row.values[colIndex] = new
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = {
                                        Text(
                                            Strings.cellPlaceholderEmpty,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(rowListState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }

        HorizontalScrollbar(
            adapter = rememberScrollbarAdapter(horizontalScrollState),
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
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

