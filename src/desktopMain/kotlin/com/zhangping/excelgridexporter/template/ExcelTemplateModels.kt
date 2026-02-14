package com.zhangping.excelgridexporter.template

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.io.File
import java.util.UUID

/**
 * 企业基本信息，用于导出 Word 的抬头。
 * 后续可在此扩展更多字段（如统一社会信用代码、地址、联系人等）。
 */
data class EnterpriseInfo(
    val name: String = "",
    val basicInfo: String = "",
)

data class ExcelTemplateDocument(
    val sourceFile: File,
    val sheets: List<ExcelTemplateSheet>,
)

data class ExcelTemplateSheet(
    val name: String,
    val columns: List<String>,
    val rows: List<List<String>>,
    val images: List<ExcelTemplateImage>,
)

data class ExcelTemplateImage(
    val indexInSheet: Int,
    val extension: String,
    val anchor: ExcelCellAnchor?,
    val bytes: ByteArray,
)

data class ExcelCellAnchor(
    val row1: Int,
    val col1: Int,
    val row2: Int,
    val col2: Int,
)

/**
 * UI 可编辑版本：把列名与每行每列都变成可观察状态，便于校验/修正后再导出。
 */
class EditableTemplateDocument(
    val sourceFile: File,
    sheets: List<ExcelTemplateSheet>,
) {
    val sheets: SnapshotStateList<EditableTemplateSheet> = mutableStateListOf<EditableTemplateSheet>().apply {
        addAll(sheets.map { EditableTemplateSheet.from(it) })
    }
}

class EditableTemplateSheet(
    val name: String,
    columns: List<String>,
    rows: List<List<String>>,
    val images: List<ExcelTemplateImage>,
) {
    val columns: SnapshotStateList<String> = mutableStateListOf<String>().apply {
        addAll(columns)
    }

    val rows: SnapshotStateList<EditableTemplateRow> = mutableStateListOf<EditableTemplateRow>().apply {
        addAll(rows.map { EditableTemplateRow(initialValues = it, colCount = columns.size) })
    }

    fun ensureColumnCount(newCount: Int) {
        if (newCount <= 0) return
        while (columns.size < newCount) columns.add("列${columns.size + 1}")
        while (columns.size > newCount) columns.removeLast()
        rows.forEach { it.ensureSize(columns.size) }
    }

    companion object {
        fun from(sheet: ExcelTemplateSheet): EditableTemplateSheet =
            EditableTemplateSheet(
                name = sheet.name,
                columns = sheet.columns,
                rows = sheet.rows,
                images = sheet.images,
            )
    }
}

class EditableTemplateRow(
    val id: String = UUID.randomUUID().toString(),
    initialValues: List<String>,
    colCount: Int,
) {
    val values: SnapshotStateList<String> = mutableStateListOf<String>().apply {
        addAll(initialValues.take(colCount))
        while (size < colCount) add("")
    }

    fun ensureSize(colCount: Int) {
        while (values.size < colCount) values.add("")
        while (values.size > colCount) values.removeLast()
    }
}

