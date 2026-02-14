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

@Composable
private fun EnterpriseInfoContent(
    enterpriseInfo: EnterpriseInfo,
    onEnterpriseInfoChange: (EnterpriseInfo) -> Unit,
    wordTemplatePath: String?,
    onWordTemplatePathChange: (String?) -> Unit,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(Strings.enterpriseHint, color = MaterialTheme.colorScheme.onSurfaceVariant)

        labelField(
            label = Strings.enterpriseLabelCompanyName,
            value = enterpriseInfo.companyName,
            onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(companyName = it)) },
            singleLine = true,
        )
        labelField(
            label = Strings.enterpriseLabelCompanyIntro,
            value = enterpriseInfo.companyIntro,
            onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(companyIntro = it)) },
            singleLine = false,
            minHeight = 120.dp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            labelField(
                label = Strings.enterpriseLabelProductName,
                value = enterpriseInfo.productName,
                onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(productName = it)) },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
            labelField(
                label = Strings.enterpriseLabelProductModel,
                value = enterpriseInfo.productModel,
                onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(productModel = it)) },
                modifier = Modifier.weight(1f),
                singleLine = true,
            )
        }
        labelField(
            label = Strings.enterpriseLabelFunctionalUnit,
            value = enterpriseInfo.functionalUnit,
            onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(functionalUnit = it)) },
            singleLine = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            labelDropdown(
                label = Strings.enterpriseLabelSystemBoundary,
                value = enterpriseInfo.systemBoundary,
                options = Strings.systemBoundaryOptions,
                onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(systemBoundary = it)) },
                modifier = Modifier.weight(1f),
            )
            labelDropdown(
                label = Strings.enterpriseLabelCarbonFootprintUnit,
                value = enterpriseInfo.carbonFootprintUnit,
                options = Strings.carbonFootprintUnitOptions,
                onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(carbonFootprintUnit = it)) },
                modifier = Modifier.weight(1f),
            )
        }
        labelField(
            label = Strings.enterpriseLabelLargestStage,
            value = enterpriseInfo.largestStage,
            onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(largestStage = it)) },
            singleLine = true,
        )
        labelField(
            label = Strings.enterpriseLabelSecondLargestStage,
            value = enterpriseInfo.secondLargestStage,
            onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(secondLargestStage = it)) },
            singleLine = true,
        )
        labelField(
            label = Strings.enterpriseLabelProcessFlow,
            value = enterpriseInfo.processFlow,
            onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(processFlow = it)) },
            singleLine = true,
        )
        labelField(
            label = Strings.enterpriseLabelTimeBoundary,
            value = enterpriseInfo.timeBoundary,
            onValueChange = { onEnterpriseInfoChange(enterpriseInfo.copy(timeBoundary = it)) },
            singleLine = true,
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                Strings.enterpriseLabelWordTemplate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = {
                    pickWordTemplateFile()?.let { file -> onWordTemplatePathChange(file.absolutePath) }
                }) {
                    Text(Strings.fileChooserOpenWordTemplate)
                }
                Text(
                    text = wordTemplatePath.takeIf { !it.isNullOrBlank() } ?: Strings.enterpriseWordTemplateNone,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (wordTemplatePath.isNullOrBlank())
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    else
                        MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                Strings.enterpriseLabelProcessFlowImage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = {
                    pickImageFile()?.let { file ->
                        onEnterpriseInfoChange(enterpriseInfo.copy(processFlowImagePath = file.absolutePath))
                    }
                }) {
                    Text(Strings.enterpriseBtnSelectImage)
                }
                Text(
                    text = enterpriseInfo.processFlowImagePath.ifBlank { "（未选择）" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enterpriseInfo.processFlowImagePath.isBlank())
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    else
                        MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    Strings.enterpriseLabelEquipmentList,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        onEnterpriseInfoChange(
                            enterpriseInfo.copy(
                                equipmentList = enterpriseInfo.equipmentList + EquipmentRow(),
                            ),
                        )
                    },
                ) {
                    Text(Strings.enterpriseBtnAddRow)
                }
            }
            EquipmentTable(
                equipmentList = enterpriseInfo.equipmentList,
                onEquipmentListChange = { onEnterpriseInfoChange(enterpriseInfo.copy(equipmentList = it)) },
            )
        }
    }
}

@Composable
private fun TemplateCommentsContent(
    comments: List<TemplateComment>,
    sourcePath: String?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            Strings.templateCommentsEmptyHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!sourcePath.isNullOrBlank()) {
            Text(
                "${Strings.templateCommentsSource}$sourcePath",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (comments.isEmpty()) {
            Text(
                "（暂无批注，或请先导入模版 Word）",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        } else {
            val grouped = comments.groupBy { it.selectedDocumentText.trim().ifBlank { "（无内容）" } }
            HorizontalDivider()
            Text(
                "共 ${comments.size} 条批注，去重后 ${grouped.size} 条",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            grouped.forEach { (text, list) ->
                val first = list.first()
                val count = list.size
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "${Strings.templateCommentsColumnAuthor}：${first.author.ifBlank { "—" }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (count > 1) {
                                Text(
                                    Strings.templateCommentsDuplicateCount(count),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            first.date?.let { date ->
                                Text(
                                    "${Strings.templateCommentsColumnDate}：$date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Text(
                        Strings.templateCommentsColumnCommentBody,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = first.text.ifBlank { "（无内容）" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        Strings.templateCommentsColumnContent,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = text.ifBlank { "（无内容）" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun labelField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp? = null
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (minHeight != null) Modifier.height(minHeight) else Modifier),
            singleLine = singleLine,
            placeholder = {
                Text(
                    Strings.cellPlaceholderEmpty,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun labelDropdown(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                placeholder = {
                    Text(
                        Strings.cellPlaceholderEmpty,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                },
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onValueChange(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EquipmentTable(
    equipmentList: List<EquipmentRow>,
    onEquipmentListChange: (List<EquipmentRow>) -> Unit,
) {
    if (equipmentList.isEmpty()) {
        Text(
            "（暂无设备，可点击「新增一行」添加）",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tableHeader(Strings.enterpriseEquipmentName, Modifier.weight(1.5f))
            tableHeader(Strings.enterpriseEquipmentModel, Modifier.weight(1.2f))
            tableHeader(Strings.enterpriseEquipmentQuantity, Modifier.weight(0.6f))
            tableHeader(Strings.enterpriseEquipmentPower, Modifier.weight(0.8f))
            tableHeader(Strings.enterpriseEquipmentUsageTime, Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        equipmentList.forEachIndexed { index, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = row.equipmentName,
                    onValueChange = {
                        onEquipmentListChange(
                            equipmentList.mapIndexed { i, r ->
                                if (i == index) r.copy(equipmentName = it) else r
                            },
                        )
                    },
                    modifier = Modifier.weight(1.5f).height(48.dp),
                    singleLine = true,
                    placeholder = { Text(Strings.cellPlaceholderEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                )
                OutlinedTextField(
                    value = row.equipmentModel,
                    onValueChange = {
                        onEquipmentListChange(
                            equipmentList.mapIndexed { i, r ->
                                if (i == index) r.copy(equipmentModel = it) else r
                            },
                        )
                    },
                    modifier = Modifier.weight(1.2f).height(48.dp),
                    singleLine = true,
                    placeholder = { Text(Strings.cellPlaceholderEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                )
                OutlinedTextField(
                    value = row.quantity,
                    onValueChange = {
                        onEquipmentListChange(
                            equipmentList.mapIndexed { i, r ->
                                if (i == index) r.copy(quantity = it) else r
                            },
                        )
                    },
                    modifier = Modifier.weight(0.6f).height(48.dp),
                    singleLine = true,
                    placeholder = { Text(Strings.cellPlaceholderEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                )
                OutlinedTextField(
                    value = row.power,
                    onValueChange = {
                        onEquipmentListChange(
                            equipmentList.mapIndexed { i, r ->
                                if (i == index) r.copy(power = it) else r
                            },
                        )
                    },
                    modifier = Modifier.weight(0.8f).height(48.dp),
                    singleLine = true,
                    placeholder = { Text(Strings.cellPlaceholderEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                )
                OutlinedTextField(
                    value = row.usageTime,
                    onValueChange = {
                        onEquipmentListChange(
                            equipmentList.mapIndexed { i, r ->
                                if (i == index) r.copy(usageTime = it) else r
                            },
                        )
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    singleLine = true,
                    placeholder = { Text(Strings.cellPlaceholderEmpty, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                )
                TextButton(
                    onClick = {
                        onEquipmentListChange(equipmentList.filterIndexed { i, _ -> i != index })
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun tableHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(vertical = 4.dp),
        fontWeight = FontWeight.Medium,
    )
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

private fun pickImageFile(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserOpenImage
        fileFilter = FileNameExtensionFilter(Strings.fileChooserImageFilterDesc, "png", "jpg", "jpeg", "gif", "bmp")
    }
    val result = chooser.showOpenDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile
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

