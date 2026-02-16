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
import com.zhangping.excelgridexporter.template.EquipmentRow
import com.zhangping.excelgridexporter.template.EnterpriseInfo
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * 「企业基本信息」Tab 内容：企业信息表单、工艺流程图、设备清单等。
 */
@Composable
fun EnterpriseInfoContent(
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
private fun labelField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minHeight: androidx.compose.ui.unit.Dp? = null,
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

private fun pickImageFile(): File? {
    val chooser = JFileChooser().apply {
        dialogTitle = Strings.fileChooserOpenImage
        fileFilter = FileNameExtensionFilter(Strings.fileChooserImageFilterDesc, "png", "jpg", "jpeg", "gif", "bmp")
    }
    val result = chooser.showOpenDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null
    return chooser.selectedFile
}
