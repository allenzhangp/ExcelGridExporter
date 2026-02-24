package com.zhangping.excelgridexporter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhangping.excelgridexporter.data.FieldsSchema
import com.zhangping.excelgridexporter.data.FormValues
import com.zhangping.excelgridexporter.data.TemplateSchema

/**
 * 第一步：表单配置。选择 fields_config、填写企业信息表单。
 */
@Composable
fun Step1Content(
    fieldsSchema: FieldsSchema?,
    fieldsConfigPath: String?,
    formValues: FormValues,
    onSelectFieldsConfig: () -> Unit,
    onFormValuesChange: (FormValues) -> Unit,
) {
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
            Button(onClick = onSelectFieldsConfig) { Text(Strings.btnSelectFieldsConfig) }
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
                onFormValuesChange = onFormValuesChange,
                wordTemplatePath = null,
                onWordTemplatePathChange = {},
                showWordTemplatePicker = false,
            )
        }
    }
}
