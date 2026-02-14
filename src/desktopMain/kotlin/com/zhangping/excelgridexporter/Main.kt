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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.concurrent.thread

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "ExcelGridExporter",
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

    // 企业基本信息
    var enterpriseName by remember { mutableStateOf("") }
    var enterpriseBasicInfo by remember { mutableStateOf("") }

    // Excel 导入与展示（导出 Word 依赖这里的导入结果）
    var importedDoc by remember { mutableStateOf<EditableTemplateDocument?>(null) }
    var selectedSheetIndex by remember { mutableStateOf(0) }
    var isImportingExcel by remember { mutableStateOf(false) }
    var isExportingWord by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    when (tabIndex) {
                        0 -> "Excel信息（导入并校验）"
                        else -> "企业基本信息"
                    },
                )
            },
            scrollBehavior = androidx.compose.material3.TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
            actions = {
                Button(
                    onClick = {
                        val input = pickInputXlsxFile() ?: return@Button
                        isImportingExcel = true
                        thread(name = "excel-import") {
                            runCatching {
                                val parsed = ExcelTemplateReader.readXlsx(input)
                                EditableTemplateDocument(
                                    sourceFile = parsed.sourceFile,
                                    sheets = parsed.sheets,
                                )
                            }.onSuccess { doc ->
                                importedDoc = doc
                                selectedSheetIndex = 0
                                dialogMessage = "导入成功：\n${input.absolutePath}"
                            }.onFailure { e ->
                                dialogMessage = "导入失败：${e.message ?: e::class.java.name}"
                            }
                            isImportingExcel = false
                        }
                    },
                    enabled = !isImportingExcel && !isExportingWord,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(if (isImportingExcel) "导入中…" else "导入Excel")
                }

                Button(
                    onClick = {
                        val doc = importedDoc
                        if (doc == null || doc.sheets.isEmpty()) {
                            dialogMessage = "请先导入一个包含数据的 Excel。"
                            return@Button
                        }
                        if (enterpriseName.isBlank() || enterpriseBasicInfo.isBlank()) {
                            dialogMessage = "企业基本信息未填写完整：\n- 企业名称、企业基本信息都需要填写。"
                            return@Button
                        }

                        val out = pickOutputDocxFile(defaultName = defaultWordName()) ?: return@Button
                        val assetsDir = File(out.parentFile, out.nameWithoutExtension + "_assets")

                        isExportingWord = true
                        thread(name = "word-export") {
                            runCatching {
                                WordExporter.exportDocx(
                                    document = doc,
                                    enterpriseInfo = EnterpriseInfo(
                                        name = enterpriseName,
                                        basicInfo = enterpriseBasicInfo,
                                    ),
                                    outputFile = out,
                                    assetsDir = assetsDir,
                                )
                            }.onSuccess {
                                dialogMessage = "导出成功：\n${out.absolutePath}\n图片已保存到：\n${assetsDir.absolutePath}"
                            }.onFailure { e ->
                                dialogMessage = "导出失败：${e.message ?: e::class.java.name}"
                            }
                            isExportingWord = false
                        }
                    },
                    enabled = importedDoc != null && !isImportingExcel && !isExportingWord,
                    modifier = Modifier.padding(end = 12.dp),
                ) {
                    Text(if (isExportingWord) "导出中…" else "导出Word")
                }
            },
        )

        Divider()

        TabRow(selectedTabIndex = tabIndex) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = { Text("Excel信息") },
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = { Text("企业基本信息") },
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
                    enterpriseName = enterpriseName,
                    onEnterpriseNameChange = { enterpriseName = it },
                    enterpriseBasicInfo = enterpriseBasicInfo,
                    onEnterpriseBasicInfoChange = { enterpriseBasicInfo = it },
                )
            }
        }
    }

    if (dialogMessage != null) {
        AlertDialog(
            onDismissRequest = { dialogMessage = null },
            confirmButton = {
                TextButton(onClick = { dialogMessage = null }) {
                    Text("知道了")
                }
            },
            title = { Text("提示") },
            text = { Text(dialogMessage.orEmpty()) },
        )
    }
}

@Composable
private fun EnterpriseInfoContent(
    enterpriseName: String,
    onEnterpriseNameChange: (String) -> Unit,
    enterpriseBasicInfo: String,
    onEnterpriseBasicInfoChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("用于导出 Word 的抬头信息（会与已导入的 Excel 数据一起导出）。", color = MaterialTheme.colorScheme.onSurfaceVariant)

        OutlinedTextField(
            value = enterpriseName,
            onValueChange = onEnterpriseNameChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("企业名称") },
        )

        OutlinedTextField(
            value = enterpriseBasicInfo,
            onValueChange = onEnterpriseBasicInfoChange,
            modifier = Modifier.fillMaxWidth().height(220.dp),
            singleLine = false,
            label = { Text("企业基本信息") },
        )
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
            Text("点击右上角“导入Excel”开始。")
        }
        return
    }

    val sheet = document.sheets.getOrNull(selectedSheetIndex)
    if (sheet == null) {
        Box(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("没有可用的 sheet。")
        }
        return
    }

    val horizontalScrollState = rememberScrollState()

    Row(
        modifier = Modifier.fillMaxSize().padding(12.dp),
    ) {
        // 左侧：sheet 列表
        Column(
            modifier = Modifier.width(240.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Text(
                text = "Sheets（${document.sheets.size}）",
                modifier = Modifier.padding(12.dp),
                fontWeight = FontWeight.SemiBold,
            )
            Divider()
            LazyColumn(Modifier.fillMaxSize()) {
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
        }

        Spacer(Modifier.width(12.dp))

        Column(Modifier.fillMaxSize()) {
            Text(
                text = "当前：${sheet.name}（列 ${sheet.columns.size}，行 ${sheet.rows.size}，图片 ${sheet.images.size}）",
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Divider()
            Spacer(Modifier.height(8.dp))

            SheetTableEditor(
                sheet = sheet,
                horizontalScrollState = horizontalScrollState,
            )
        }
    }
}

@Composable
private fun SheetTableEditor(
    sheet: EditableTemplateSheet,
    horizontalScrollState: androidx.compose.foundation.ScrollState,
) {
    if (sheet.columns.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("（该 sheet 未解析到表格数据）")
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
            OutlinedTextField(
                value = sheet.columns[colIndex],
                onValueChange = { sheet.columns[colIndex] = it },
                modifier = Modifier.width(180.dp).padding(horizontal = 6.dp),
                singleLine = true,
                label = { Text("列${colIndex + 1}") },
            )
        }
    }

    Spacer(Modifier.height(8.dp))

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
                        OutlinedTextField(
                            value = row.values.getOrNull(colIndex).orEmpty(),
                            onValueChange = { new ->
                                row.ensureSize(sheet.columns.size)
                                row.values[colIndex] = new
                            },
                            modifier = Modifier.width(180.dp).padding(horizontal = 6.dp),
                            singleLine = true,
                            label = { Text(sheet.columns[colIndex]) },
                        )
                    }
                }
            }
        }
    }
}

private fun pickInputXlsxFile(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = "选择 Excel（.xlsx）"
        fileFilter = FileNameExtensionFilter("Excel (*.xlsx)", "xlsx")
    }
    val result = chooser.showOpenDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null
    val selected = chooser.selectedFile ?: return null
    return selected
}

private fun pickOutputDocxFile(defaultName: String): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = "导出为 Word（.docx）"
        fileFilter = FileNameExtensionFilter("Word (*.docx)", "docx")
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
    return "export_$ts.docx"
}

