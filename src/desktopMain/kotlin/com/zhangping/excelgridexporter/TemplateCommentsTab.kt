package com.zhangping.excelgridexporter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhangping.excelgridexporter.template.TemplateComment

/**
 * 「模版批注」Tab 内容：展示导入模版 Word 的批注列表（批注内容 + 锚定内容）。
 */
@Composable
fun TemplateCommentsContent(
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
            val withIndex = comments.mapIndexed { index, c -> c to (index + 1) }
            val grouped = withIndex.groupBy { (c, _) -> c.selectedDocumentText.trim().ifBlank { "（无内容）" } }
            HorizontalDivider()
            Text(
                "共 ${comments.size} 条批注，去重后 ${grouped.size} 条",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            grouped.forEach { (anchorText, list) ->
                val (first, _) = list.first()
                val serialNumbers = list.map { (_, num) -> num }.sorted()
                val serialText = if (serialNumbers.size == 1) "第 ${serialNumbers[0]} 条" else "第 ${serialNumbers.joinToString("、")} 条"
                val count = list.size
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false),
                        ) {
                            Text(
                                serialText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "${Strings.templateCommentsColumnAuthor}：${first.author.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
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
                    SelectionContainer(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = first.text.ifBlank { "（无内容）" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        Strings.templateCommentsColumnContent,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SelectionContainer(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = anchorText.ifBlank { "（无内容）" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
