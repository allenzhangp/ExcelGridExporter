package com.zhangping.excelgridexporter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.zhangping.excelgridexporter.data.FieldsSchema
import com.zhangping.excelgridexporter.data.FormValues
import com.zhangping.excelgridexporter.data.NodesSchema
import com.zhangping.excelgridexporter.data.TemplateSchema
import com.zhangping.excelgridexporter.template.EditableTemplateDocument
import com.zhangping.excelgridexporter.template.ExcelTemplateReader
import com.zhangping.excelgridexporter.template.WordExporter
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = Strings.appTitle) {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) { App() }
        }
    }
}

@Composable
private fun App() {
    var currentStep by remember { mutableStateOf(1) }
    var dialogMessage by remember { mutableStateOf<String?>(null) }

    var fieldsSchema by remember { mutableStateOf<FieldsSchema?>(null) }
    var fieldsConfigPath by remember { mutableStateOf<String?>(UserPreferences.getLastFieldsConfigPath()) }
    var formValues by remember { mutableStateOf<FormValues>(FormValues()) }

    LaunchedEffect(fieldsConfigPath) {
        val path = fieldsConfigPath
        fieldsSchema = when {
            !path.isNullOrBlank() && File(path).exists() -> ConfigLoader.loadFieldsSchemaFromPath(path)
            else -> ConfigLoader.loadFieldsSchema()
        }
        fieldsSchema?.let { formValues = FormValues.fromFieldsSchema(it) }
    }

    var importedDoc by remember { mutableStateOf<EditableTemplateDocument?>(null) }
    var selectedSheetIndex by remember { mutableStateOf(0) }
    var isImportingExcel by remember { mutableStateOf(false) }

    var nodesSchema by remember { mutableStateOf<NodesSchema?>(null) }
    var nodesConfigPath by remember { mutableStateOf<String?>(UserPreferences.getLastNodesConfigPath()) }
    var wordTemplatePath by remember { mutableStateOf<String?>(null) }
    var isExportingWord by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Pair<Long, Long?>?>(null) } // (downloaded, total)
    var updateResult by remember { mutableStateOf<UpdateChecker.Result?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        when (val r = UpdateChecker.check()) {
            is UpdateChecker.Result.NewVersion -> updateResult = r
            is UpdateChecker.Result.AlreadyLatest, is UpdateChecker.Result.Error -> { /* 启动时仅在新版本时提示 */ }
        }
    }

    LaunchedEffect(nodesConfigPath) {
        nodesSchema = when {
            !nodesConfigPath.isNullOrBlank() && File(nodesConfigPath!!).exists() ->
                ConfigLoader.loadNodesSchemaFromPath(nodesConfigPath!!)
            else -> ConfigLoader.loadNodesSchema()
        }
    }

    val schemaForExport = remember(fieldsSchema, nodesSchema) {
        TemplateSchema(fieldsSchema = fieldsSchema, nodesSchema = nodesSchema)
    }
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
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(0.dp),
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "v${Version.VERSION}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
                TextButton(
                    onClick = {
                        isCheckingUpdate = true
                        updateResult = null
                        scope.launch {
                            updateResult = UpdateChecker.check()
                            isCheckingUpdate = false
                        }
                    },
                    enabled = !isCheckingUpdate,
                ) {
                    Text(if (isCheckingUpdate) Strings.btnCheckingUpdate else Strings.btnCheckUpdate)
                }
            }
        }
        LinearProgressIndicator(progress = { currentStep / 3f }, modifier = Modifier.fillMaxWidth())
        HorizontalDivider()

        Column(
            Modifier.weight(1f).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f).fillMaxWidth()) {
                when (currentStep) {
                    1 -> Step1Content(
                        fieldsSchema = fieldsSchema,
                        fieldsConfigPath = fieldsConfigPath,
                        formValues = formValues,
                        onSelectFieldsConfig = {
                            pickJsonFile(Strings.fileChooserFieldsConfig)?.let { file ->
                                ConfigLoader.loadFieldsSchemaFromPath(file.absolutePath)?.let { s ->
                                    fieldsSchema = s
                                    formValues = FormValues.fromFieldsSchema(s)
                                    fieldsConfigPath = file.absolutePath
                                    UserPreferences.setLastFieldsConfigPath(file.absolutePath)
                                    dialogMessage = Strings.msgImportSuccess(file.absolutePath)
                                }
                            }
                        },
                        onFormValuesChange = { formValues = it },
                    )
                    2 -> Step2Content(
                        document = importedDoc,
                        selectedSheetIndex = selectedSheetIndex,
                        isImportingExcel = isImportingExcel,
                        onImportExcel = {
                            pickInputXlsxFile()?.let { input ->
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
                            }
                        },
                        onSelectSheet = { selectedSheetIndex = it },
                    )
                    3 -> Step3Content(
                        nodesSchema = nodesSchema,
                        nodesConfigPath = nodesConfigPath,
                        wordTemplatePath = wordTemplatePath,
                        previewMap = previewMap,
                        onSelectNodesConfig = {
                            pickJsonFile(Strings.fileChooserNodesConfig)?.let { file ->
                                ConfigLoader.loadNodesSchemaFromPath(file.absolutePath)?.let { s ->
                                    nodesSchema = s
                                    nodesConfigPath = file.absolutePath
                                    UserPreferences.setLastNodesConfigPath(file.absolutePath)
                                    dialogMessage = Strings.msgImportSuccess(file.absolutePath)
                                }
                            }
                        },
                        onSelectWordTemplate = {
                            pickWordTemplateFile()?.let { wordTemplatePath = it.absolutePath }
                        },
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    UserPreferences.clear()
                    fieldsConfigPath = null
                    nodesConfigPath = null
                    dialogMessage = Strings.msgClearedSavedConfigPaths
                }) { Text(Strings.btnClearSavedConfigPaths) }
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
                                    result.onSuccess { dialogMessage = Strings.msgExportSuccess(out.absolutePath) }
                                        .onFailure { e -> dialogMessage = Strings.msgExportFailure(e.message ?: e::class.java.name) }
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

    updateResult?.let { r ->
        when (r) {
            is UpdateChecker.Result.NewVersion -> AlertDialog(
                onDismissRequest = { if (!isDownloadingUpdate) updateResult = null },
                title = { Text(Strings.dialogTitleHint) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(Strings.msgUpdateNewVersion(r.version))
                        if (isDownloadingUpdate) {
                            val (downloaded, total) = downloadProgress ?: (0L to null)
                            val progress = when {
                                total != null && total > 0 -> (downloaded.toFloat() / total).coerceIn(0f, 1f)
                                else -> Float.NaN
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (downloaded > 0 || total != null) {
                                Text(
                                    text = Strings.downloadProgressText(downloaded, total),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                val downloadUrl = r.downloadUrl
                                if (downloadUrl == null) {
                                    runCatching { Desktop.getDesktop().browse(URI.create(r.releaseUrl)) }
                                    updateResult = null
                                    return@TextButton
                                }
                                val defaultName = UpdateChecker.fileNameFromUrl(downloadUrl)
                                val dest = pickSaveFileForUpdate(defaultName) ?: return@TextButton
                                isDownloadingUpdate = true
                                downloadProgress = 0L to null
                                scope.launch {
                                    val result = UpdateChecker.downloadToFile(downloadUrl, dest) { d, t ->
                                        scope.launch(Dispatchers.Main) { downloadProgress = d to t }
                                    }
                                    withContext(Dispatchers.Main) {
                                        isDownloadingUpdate = false
                                        downloadProgress = null
                                        updateResult = null
                                        dialogMessage = result.fold(
                                            { Strings.msgUpdateDownloadSuccess(dest.absolutePath) },
                                            { e: Throwable -> Strings.msgUpdateDownloadFailure(e.message ?: e.javaClass.simpleName) }
                                        )
                                    }
                                }
                            },
                            enabled = !isDownloadingUpdate,
                        ) { Text(if (isDownloadingUpdate) Strings.btnUpdateDownloading else Strings.btnUpdateDownload) }
                        TextButton(
                            onClick = {
                                runCatching { Desktop.getDesktop().browse(URI.create(r.releaseUrl)) }
                                updateResult = null
                            },
                            enabled = !isDownloadingUpdate,
                        ) { Text(Strings.btnUpdateOpenPage) }
                    }
                },
                dismissButton = { TextButton(onClick = { updateResult = null }, enabled = !isDownloadingUpdate) { Text(Strings.btnOk) } },
            )
            is UpdateChecker.Result.AlreadyLatest -> AlertDialog(
                onDismissRequest = { updateResult = null },
                confirmButton = { TextButton(onClick = { updateResult = null }) { Text(Strings.btnOk) } },
                title = { Text(Strings.dialogTitleHint) },
                text = { Text(Strings.msgUpdateAlreadyLatest) },
            )
            is UpdateChecker.Result.Error -> AlertDialog(
                onDismissRequest = { updateResult = null },
                confirmButton = { TextButton(onClick = { updateResult = null }) { Text(Strings.btnOk) } },
                title = { Text(Strings.dialogTitleHint) },
                text = { Text(Strings.msgUpdateError(r.message)) },
            )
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
    return if (selected.name.endsWith(".docx", ignoreCase = true)) selected
    else File(selected.parentFile, selected.name + ".docx")
}

/** 选择新版本安装包保存位置，[defaultFileName] 为建议文件名（如从下载 URL 解析得到） */
private fun pickSaveFileForUpdate(defaultFileName: String): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserSaveUpdate
        selectedFile = File(defaultFileName)
    }
    if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile
}

private fun defaultWordName(): String =
    DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now()).let { Strings.defaultWordFileName(it) }
