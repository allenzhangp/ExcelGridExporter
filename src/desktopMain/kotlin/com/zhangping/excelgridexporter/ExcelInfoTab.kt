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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhangping.excelgridexporter.template.EditableTemplateDocument
import com.zhangping.excelgridexporter.template.EditableTemplateSheet

/**
 * 「Excel 信息」Tab 内容：展示导入的 Excel 文档、sheet 列表与可编辑表格。
 */
@Composable
fun ExcelInfoContent(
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
    horizontalScrollState: ScrollState,
    rowListState: LazyListState,
) {
    if (sheet.columns.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(Strings.excelInfoNoTableData)
        }
        return
    }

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
