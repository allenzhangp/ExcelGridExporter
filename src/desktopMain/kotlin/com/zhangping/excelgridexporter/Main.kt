package com.zhangping.excelgridexporter

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.zhangping.excelgridexporter.data.FieldsSchema
import com.zhangping.excelgridexporter.data.FormValues
import com.zhangping.excelgridexporter.data.NodesSchema
import com.zhangping.excelgridexporter.data.TemplateSchema
import com.zhangping.excelgridexporter.template.EditableTemplateDocument
import com.zhangping.excelgridexporter.template.ExcelTemplateReader
import com.zhangping.excelgridexporter.template.PreviewItem
import com.zhangping.excelgridexporter.template.WordExporter
import java.io.File
import java.time.LocalDateTime
import javax.imageio.ImageIO
import org.jetbrains.skiko.toBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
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

@Composable
private fun App() {
    var currentStep by remember { mutableStateOf(1) }
    var dialogMessage by remember { mutableStateOf<String?>(null) }

    // Step 1: fields config + form
    var fieldsSchema by remember {
        mutableStateOf<FieldsSchema?>(null)
    }
    var fieldsConfigPath by remember { mutableStateOf<String?>(UserPreferences.getLastFieldsConfigPath()) }
    var formValues by remember { mutableStateOf<FormValues>(FormValues()) }

    LaunchedEffect(fieldsConfigPath) {
        val path = fieldsConfigPath
        val schema = if (!path.isNullOrBlank()) {
            val f = File(path)
            if (f.exists()) ConfigLoader.loadFieldsSchemaFromPath(path) else ConfigLoader.loadFieldsSchema()
        } else {
            ConfigLoader.loadFieldsSchema()
        }
        fieldsSchema = schema
        if (schema != null) formValues = FormValues.fromFieldsSchema(schema)
    }

    // Step 2: Excel
    var importedDoc by remember { mutableStateOf<EditableTemplateDocument?>(null) }
    var selectedSheetIndex by remember { mutableStateOf(0) }
    var isImportingExcel by remember { mutableStateOf(false) }

    // Step 3: nodes config + preview + export
    var nodesSchema by remember { mutableStateOf<NodesSchema?>(null) }
    var nodesConfigPath by remember { mutableStateOf<String?>(UserPreferences.getLastNodesConfigPath()) }
    var wordTemplatePath by remember { mutableStateOf<String?>(null) }
    var isExportingWord by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(nodesConfigPath) {
        val path = nodesConfigPath
        nodesSchema = when {
            !path.isNullOrBlank() && File(path).exists() -> ConfigLoader.loadNodesSchemaFromPath(path)
            else -> ConfigLoader.loadNodesSchema()
        }
    }

    val schemaForExport = remember(fieldsSchema, nodesSchema) {
        TemplateSchema(fieldsSchema = fieldsSchema, nodesSchema = nodesSchema)
    }
    // 预览用与导入相同的读取路径（含公式求值）：从 Excel 文件重新读取，确保 EXCEL_RANGE 等显示计算结果
    val previewMap = remember(formValues, importedDoc, nodesSchema, schemaForExport) {
        nodesSchema?.nodes?.let { nodes ->
            val docForPreview = importedDoc?.let { doc ->
                if (doc.sourceFile.exists()) {
                    runCatching {
                        val parsed = ExcelTemplateReader.readXlsx(doc.sourceFile)
                        EditableTemplateDocument(parsed.sourceFile, parsed.sheets)
                    }.getOrNull() ?: doc
                } else doc
            } ?: importedDoc
            WordExporter.buildExportPreview(nodes, formValues, docForPreview, schemaForExport)
        }.orEmpty()
    }

    Column(Modifier.fillMaxSize()) {
        // 步骤指示
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(1, 2, 3).forEach { step ->
                val selected = currentStep == step
                Text(
                    text = when (step) {
                        1 -> Strings.wizardStep1Title
                        2 -> Strings.wizardStep2Title
                        else -> Strings.wizardStep3Title
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (step < 3) Text(" → ", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LinearProgressIndicator(
            progress = { currentStep / 3f },
            modifier = Modifier.fillMaxWidth(),
        )
        HorizontalDivider()

        // 步骤内容：用 weight(1f) 限制高度；每步内部单独处理滚动，避免 LazyColumn 收到无限高度
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f).fillMaxWidth()) {
                when (currentStep) {
                    1 -> {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                Strings.wizardStep1Hint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(Strings.wizardFieldsConfigSource, style = MaterialTheme.typography.bodySmall)
                                Button(onClick = {
                                    pickJsonFile(Strings.fileChooserFieldsConfig)?.let { file ->
                                        ConfigLoader.loadFieldsSchemaFromPath(file.absolutePath)?.let { s ->
                                            fieldsSchema = s
                                            formValues = FormValues.fromFieldsSchema(s)
                                            fieldsConfigPath = file.absolutePath
                                            UserPreferences.setLastFieldsConfigPath(file.absolutePath)
                                            dialogMessage = Strings.msgImportSuccess(file.absolutePath)
                                        }
                                    }
                                }) { Text(Strings.btnSelectFieldsConfig) }
                                Text(
                                    text = fieldsConfigPath?.takeIf { it.isNotBlank() } ?: Strings.wizardUsingBuiltIn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                EnterpriseInfoContent(
                                    schema = TemplateSchema(fieldsSchema = fieldsSchema, nodesSchema = null),
                                    formValues = formValues,
                                    onFormValuesChange = { formValues = it },
                                    wordTemplatePath = null,
                                    onWordTemplatePathChange = {},
                                    showWordTemplatePicker = false,
                                )
                            }
                        }
                    }

                    2 -> {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                Strings.wizardStep2Hint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    val input = pickInputXlsxFile() ?: return@Button
                                    isImportingExcel = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val parsed = ExcelTemplateReader.readXlsx(input)
                                                EditableTemplateDocument(parsed.sourceFile, parsed.sheets)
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
                            ) {
                                Text(if (isImportingExcel) Strings.btnImporting else Strings.btnImportExcel)
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                ExcelInfoContent(
                                    document = importedDoc,
                                    selectedSheetIndex = selectedSheetIndex,
                                    onSelectSheet = { selectedSheetIndex = it },
                                )
                            }
                        }
                    }

                    3 -> {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                Strings.wizardStep3Hint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(Strings.wizardNodesConfigSource, style = MaterialTheme.typography.bodySmall)
                                Button(onClick = {
                                    pickJsonFile(Strings.fileChooserNodesConfig)?.let { file ->
                                        ConfigLoader.loadNodesSchemaFromPath(file.absolutePath)?.let { s ->
                                            nodesSchema = s
                                            nodesConfigPath = file.absolutePath
                                            UserPreferences.setLastNodesConfigPath(file.absolutePath)
                                            dialogMessage = Strings.msgImportSuccess(file.absolutePath)
                                        }
                                    }
                                }) { Text(Strings.btnSelectNodesConfig) }
                                Text(
                                    text = nodesConfigPath?.takeIf { it.isNotBlank() } ?: Strings.wizardUsingBuiltIn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Word 模版（可选）：", style = MaterialTheme.typography.bodySmall)
                                Button(onClick = {
                                    pickWordTemplateFile()?.let { wordTemplatePath = it.absolutePath }
                                }) { Text(Strings.fileChooserOpenWordTemplate) }
                                Text(
                                    text = wordTemplatePath?.takeIf { it.isNotBlank() } ?: "（未选择）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(Strings.wizardPreviewTitle, style = MaterialTheme.typography.titleSmall)
                            if (previewMap.isEmpty()) {
                                Text(
                                    Strings.wizardPreviewEmpty,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                previewMap.forEach { (nodeId, item) ->
                                    PreviewItemRow(nodeId = nodeId, item = item)
                                }
                            }
                        }
                    }
                }
            }

            // 上一步 / 下一步；最后一步显示「导出 Word」
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        UserPreferences.clear()
                        fieldsConfigPath = null
                        nodesConfigPath = null
                        dialogMessage = Strings.msgClearedSavedConfigPaths
                    }) { Text(Strings.btnClearSavedConfigPaths) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (currentStep > 1) {
                        Button(onClick = { currentStep-- }) { Text(Strings.btnPrevStep) }
                    }
                    if (currentStep < 3) {
                        Button(
                            onClick = { currentStep++ },
                            modifier = if (currentStep > 1) Modifier.padding(start = 8.dp) else Modifier,
                        ) { Text(Strings.btnNextStep) }
                    } else {
                        Button(
                            onClick = {
                                val doc = importedDoc
                                if (doc == null || doc.sheets.isEmpty()) {
                                    dialogMessage = Strings.msgExportNeedExcel
                                    return@Button
                                }
                                val templatePath = wordTemplatePath?.takeIf { it.isNotBlank() }
                                if (templatePath.isNullOrBlank() || !File(templatePath).exists()) {
                                    dialogMessage = Strings.msgExportNeedWordTemplate
                                    return@Button
                                }
                                val out = pickOutputDocxFile(defaultName = defaultWordName()) ?: return@Button
                                isExportingWord = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            WordExporter.exportDocx(
                                                document = doc,
                                                formValues = formValues,
                                                schema = schemaForExport,
                                                wordTemplatePath = templatePath!!,
                                                outputFile = out,
                                            )
                                        }
                                    }
                                    result.onSuccess {
                                        dialogMessage = Strings.msgExportSuccess(out.absolutePath)
                                    }.onFailure { e ->
                                        dialogMessage = Strings.msgExportFailure(e.message ?: e::class.java.name)
                                    }
                                    isExportingWord = false
                                }
                            },
                            enabled = importedDoc != null && !isExportingWord,
                            modifier = if (currentStep > 1) Modifier.padding(start = 8.dp) else Modifier,
                        ) {
                            Text(if (isExportingWord) Strings.btnExporting else Strings.btnExportWordStep)
                        }
                    }
                }
            }
        }
    }

    if (dialogMessage != null) {
        AlertDialog(
            onDismissRequest = { dialogMessage = null },
            confirmButton = { TextButton(onClick = { dialogMessage = null }) { Text(Strings.btnOk) } },
            title = { Text(Strings.dialogTitleHint) },
            text = { Text(dialogMessage.orEmpty()) },
        )
    }
}

@Composable
private fun PreviewItemRow(nodeId: String, item: PreviewItem) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("{{$nodeId}}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        when (item) {
            is PreviewItem.Text -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(" → ", style = MaterialTheme.typography.bodySmall)
                    Text(item.value.take(200).ifBlank { "（空）" }, style = MaterialTheme.typography.bodySmall)
                }
            }

            is PreviewItem.Table -> {
                Column(
                    Modifier.fillMaxWidth().padding(top = 4.dp).border(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(4.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item.headers.forEach { h ->
                            Text(h, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                    item.rows.take(10).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            row.forEach { cell ->
                                Text(
                                    cell.take(50),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (item.rows.size > 10) {
                        Text(
                            "… 共 ${item.rows.size} 行",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is PreviewItem.Image -> {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(" → （图片）", style = MaterialTheme.typography.bodySmall)
                    if (item.path.isNotBlank()) {
                        val path = item.path
                        val imageBitmap = remember(path) {
                            runCatching {
                                val file = java.io.File(path)
                                if (!file.exists()) return@runCatching null
                                val buf = javax.imageio.ImageIO.read(file) ?: return@runCatching null
                                buf.toBitmap().asComposeImageBitmap()
                            }.getOrNull()
                        }
                        if (imageBitmap != null) {
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = null,
                                modifier = Modifier.size(160.dp),
                                contentScale = ContentScale.Fit,
                            )
                        } else {
                            Text(
                                path.take(120),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun pickInputXlsxFile(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserOpenExcel
        fileFilter = FileNameExtensionFilter(Strings.fileChooserExcelFilterDesc, "xlsx")
    }
    if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile
}

private fun pickJsonFile(dialogTitle: String): File? {
    val chooser = JFileChooser().apply {
        this.dialogTitle = dialogTitle
        fileFilter = FileNameExtensionFilter(Strings.fileChooserJsonFilterDesc, "json")
    }
    if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile
}

private fun pickWordTemplateFile(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserOpenWordTemplate
        fileFilter = FileNameExtensionFilter(Strings.fileChooserWordTemplateFilterDesc, "docx")
    }
    if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile
}

private fun pickOutputDocxFile(defaultName: String): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserSaveWord
        fileFilter = FileNameExtensionFilter(Strings.fileChooserWordFilterDesc, "docx")
        selectedFile = File(defaultName)
    }
    if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) return null
    val selected = chooser.selectedFile ?: return null
    return if (selected.name.endsWith(".docx", ignoreCase = true)) selected else File(
        selected.parentFile, selected.name + ".docx"
    )
}

private fun defaultWordName(): String {
    val ts = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now())
    return Strings.defaultWordFileName(ts)
}
