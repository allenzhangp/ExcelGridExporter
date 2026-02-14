package com.zhangping.excelgridexporter

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
    val rows = remember { mutableStateListOf<RowModel>() }
    val horizontalScrollState = rememberScrollState()

    var dialogMessage by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (rows.isEmpty()) rows.add(RowModel())
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("表格编辑 → 导出 Excel") },
            scrollBehavior = androidx.compose.material3.TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState()),
            actions = {
                Button(
                    onClick = { rows.add(RowModel()) },
                    enabled = !isExporting,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text("新增行")
                }

                Button(
                    onClick = {
                        val out = pickOutputXlsxFile(defaultName = defaultFileName())
                        if (out == null) return@Button

                        isExporting = true
                        thread(name = "excel-export") {
                            runCatching {
                                ExcelExporter.exportXlsx(
                                    columns = COLUMNS,
                                    rows = rows.toList(),
                                    outputFile = out,
                                )
                            }.onSuccess {
                                dialogMessage = "导出成功：\n${out.absolutePath}"
                            }.onFailure { e ->
                                dialogMessage = "导出失败：${e.message ?: e::class.java.name}"
                            }
                            isExporting = false
                        }
                    },
                    enabled = !isExporting,
                    modifier = Modifier.padding(end = 12.dp),
                ) {
                    Text(if (isExporting) "导出中…" else "一键导出 Excel")
                }
            },
        )

        Divider()

        // 表头 + 表体：固定列名，横向可滚动
        Column(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
        ) {
            HeaderRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(horizontalScrollState),
            )

            Spacer(Modifier.height(8.dp))

            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = rows,
                        key = { it.id },
                    ) { row ->
                        DataRow(
                            row = row,
                            onDelete = {
                                if (rows.size <= 1) {
                                    dialogMessage = "至少保留 1 行。"
                                } else {
                                    rows.remove(row)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(horizontalScrollState),
                        )
                    }
                }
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
private fun HeaderRow(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(52.dp)) // 给“删除”按钮留位置

        COLUMNS.forEach { col ->
            Box(
                modifier = Modifier
                    .width(col.width)
                    .padding(horizontal = 6.dp),
            ) {
                Text(
                    text = col.title,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DataRow(
    row: RowModel,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(Color(0xFFF8F9FB))
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .padding(start = 8.dp, end = 8.dp)
                .size(36.dp),
        ) {
            // 不引入额外图标依赖，使用简单字符
            Text("删")
        }

        COLUMNS.forEachIndexed { colIndex, col ->
            OutlinedTextField(
                value = row.values[colIndex],
                onValueChange = { row.values[colIndex] = it },
                modifier = Modifier
                    .width(col.width)
                    .padding(horizontal = 6.dp),
                singleLine = true,
                label = { Text(col.title) },
            )
        }
    }
}

private fun pickOutputXlsxFile(defaultName: String): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = "导出为 Excel（.xlsx）"
        fileFilter = FileNameExtensionFilter("Excel (*.xlsx)", "xlsx")
        selectedFile = File(defaultName)
    }
    val result = chooser.showSaveDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null

    val selected = chooser.selectedFile ?: return null
    return if (selected.name.endsWith(".xlsx", ignoreCase = true)) {
        selected
    } else {
        File(selected.parentFile, selected.name + ".xlsx")
    }
}

private fun defaultFileName(): String {
    val ts = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now())
    return "export_$ts.xlsx"
}

