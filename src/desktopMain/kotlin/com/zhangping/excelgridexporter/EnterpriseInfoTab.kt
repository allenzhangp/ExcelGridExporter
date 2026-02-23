package com.zhangping.excelgridexporter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhangping.excelgridexporter.data.Field
import com.zhangping.excelgridexporter.data.FormValues
import com.zhangping.excelgridexporter.data.TemplateSchema
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * 「企业基本信息」Tab 内容：由 config.fields 驱动，表单与表格读写 FormValues。
 */
@Composable
fun EnterpriseInfoContent(
    schema: TemplateSchema?,
    formValues: FormValues,
    onFormValuesChange: (FormValues) -> Unit,
    wordTemplatePath: String?,
    onWordTemplatePathChange: (String?) -> Unit,
    showWordTemplatePicker: Boolean = true,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(Strings.enterpriseHint, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (showWordTemplatePicker) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Word 导出模版（可选）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        pickWordTemplateFile()?.let { onWordTemplatePathChange(it.absolutePath) }
                    },
                ) {
                    Text(Strings.fileChooserOpenWordTemplate)
                }
                Text(
                    text = if (wordTemplatePath.isNullOrBlank()) "（未选择）" else wordTemplatePath,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (wordTemplatePath.isNullOrBlank())
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    else
                        MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        val fields = schema?.fields
        if (fields.isNullOrEmpty()) {
            Text(
                "请确保 fields_config.json 含字段定义",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        } else {
            fields.entries.forEach { (fieldKey, field) ->
                when (field.type) {
                    "text" -> {
                        val isMultiline = fieldKey == "companyIntro"
                        labelField(
                            label = field.label,
                            value = formValues.getText(fieldKey),
                            onValueChange = { onFormValuesChange(formValues.setText(fieldKey, it)) },
                            singleLine = !isMultiline,
                            minHeight = if (isMultiline) 120.dp else null,
                            placeholder = field.placeholder,
                        )
                    }
                    "select" -> {
                        val options = field.options ?: emptyList()
                        val optionLabels = options.map { it.label }
                        val currentValue = formValues.getText(fieldKey)
                        val currentLabel = options.find { it.value == currentValue }?.label ?: currentValue
                        labelDropdown(
                            label = field.label,
                            value = currentLabel,
                            optionsWithValues = options,
                            onValueChange = { value -> onFormValuesChange(formValues.setText(fieldKey, value)) },
                        )
                    }
                    "image" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                field.label,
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
                                        onFormValuesChange(formValues.setImagePath(fieldKey, file.absolutePath))
                                    }
                                }) {
                                    Text(Strings.enterpriseBtnSelectImage)
                                }
                                Text(
                                    text = formValues.getImagePath(fieldKey).ifBlank { "（未选择）" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (formValues.getImagePath(fieldKey).isBlank())
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    else
                                        MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    "table" -> {
                        val columns = field.columns ?: emptyList()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    field.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = {
                                        val rows = formValues.getTable(fieldKey) + emptyMap<String, String>()
                                        onFormValuesChange(formValues.setTable(fieldKey, rows))
                                    },
                                ) {
                                    Text(Strings.enterpriseBtnAddRow)
                                }
                            }
                            ConfigTable(
                                columns = columns,
                                rows = formValues.getTable(fieldKey),
                                onRowsChange = { onFormValuesChange(formValues.setTable(fieldKey, it)) },
                            )
                        }
                    }
                    else -> {
                        labelField(
                            label = field.label,
                            value = formValues.getText(fieldKey),
                            onValueChange = { onFormValuesChange(formValues.setText(fieldKey, it)) },
                            singleLine = true,
                            placeholder = field.placeholder,
                        )
                    }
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
    minHeight: androidx.compose.ui.unit.Dp? = null,
    placeholder: String? = null,
) {
    val placeholderText = placeholder ?: Strings.cellPlaceholderEmpty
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
                    placeholderText,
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
    optionsWithValues: List<com.zhangping.excelgridexporter.data.Option>,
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
                optionsWithValues.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onValueChange(option.value)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigTable(
    columns: List<Field>,
    rows: List<Map<String, String>>,
    onRowsChange: (List<Map<String, String>>) -> Unit,
) {
    if (columns.isEmpty()) return
    if (rows.isEmpty()) {
        Text(
            "（暂无数据，可点击「新增一行」添加）",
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
            columns.forEach { col ->
                tableHeader(col.label, Modifier.weight(1f))
            }
            Spacer(Modifier.width(48.dp))
        }
        rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                columns.forEach { col ->
                    val colKey = col.key ?: col.label
                    val value = row[colKey].orEmpty()
                    OutlinedTextField(
                        value = value,
                        onValueChange = { new ->
                            val newRows = rows.toMutableList()
                            val newRow = row.toMutableMap().apply { put(colKey, new) }
                            newRows[rowIndex] = newRow
                            onRowsChange(newRows)
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        singleLine = true,
                        placeholder = {
                            Text(
                                Strings.cellPlaceholderEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                        },
                    )
                }
                TextButton(
                    onClick = { onRowsChange(rows.filterIndexed { i, _ -> i != rowIndex }) },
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
