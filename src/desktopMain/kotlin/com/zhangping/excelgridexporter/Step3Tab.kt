package com.zhangping.excelgridexporter

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.zhangping.excelgridexporter.data.NodesSchema
import com.zhangping.excelgridexporter.template.PreviewItem
import javax.imageio.ImageIO
import org.jetbrains.skiko.toBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap

/**
 * 第三步：预览与导出 Word。选择 nodes_config、Word 模版，预览占位符内容，导出 docx。
 */
@Composable
fun Step3Content(
    nodesSchema: NodesSchema?,
    nodesConfigPath: String?,
    wordTemplatePath: String?,
    previewMap: Map<String, PreviewItem>,
    onSelectNodesConfig: () -> Unit,
    onSelectWordTemplate: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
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
            Button(onClick = onSelectNodesConfig) { Text(Strings.btnSelectNodesConfig) }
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
            Button(onClick = onSelectWordTemplate) { Text(Strings.fileChooserOpenWordTemplate) }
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
                PreviewItemRow(
                    nodeId = nodeId,
                    item = item,
                    desc = nodesSchema?.nodes?.get(nodeId)?.desc,
                )
            }
        }
    }
}

@Composable
private fun PreviewItemRow(nodeId: String, item: PreviewItem, desc: String? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row() {
            if (!desc.isNullOrBlank()) {
                Text(
                    modifier = Modifier.padding(end = 4.dp),
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("{{$nodeId}}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }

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
                    val colCount = item.headers.size.coerceAtLeast(1)
                    Row(
                        Modifier.fillMaxWidth().padding(4.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item.headers.forEach { h ->
                            Text(
                                h,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth(1f / colCount)
                            )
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
                                    modifier = Modifier.fillMaxWidth(1f / colCount)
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
                                val buf = ImageIO.read(file) ?: return@runCatching null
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
