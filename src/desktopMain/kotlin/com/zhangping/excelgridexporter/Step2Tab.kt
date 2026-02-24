package com.zhangping.excelgridexporter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhangping.excelgridexporter.template.EditableTemplateDocument

/**
 * 第二步：导入 Excel。选择 xlsx 文件、展示 sheet 与表格。
 */
@Composable
fun Step2Content(
    document: EditableTemplateDocument?,
    selectedSheetIndex: Int,
    isImportingExcel: Boolean,
    onImportExcel: () -> Unit,
    onSelectSheet: (Int) -> Unit,
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            Strings.wizardStep2Hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onImportExcel) {
            Text(if (isImportingExcel) Strings.btnImporting else Strings.btnImportExcel)
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            ExcelInfoContent(
                document = document,
                selectedSheetIndex = selectedSheetIndex,
                onSelectSheet = onSelectSheet,
            )
        }
    }
}
