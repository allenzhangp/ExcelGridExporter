package com.zhangping.excelgridexporter

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream

object ExcelExporter {
    /**
     * 导出为 .xlsx：
     * - 第一行：表头（固定列名）
     * - 后续行：用户编辑的内容
     */
    fun exportXlsx(
        columns: List<ColumnDef>,
        rows: List<RowModel>,
        outputFile: File,
        sheetName: String = "Sheet1",
    ) {
        require(columns.isNotEmpty()) { "columns 不能为空" }
        require(outputFile.extension.equals("xlsx", ignoreCase = true)) { "outputFile 必须是 .xlsx" }

        outputFile.parentFile?.mkdirs()

        XSSFWorkbook().use { wb ->
            val sheet = wb.createSheet(sheetName)

            val header = sheet.createRow(0)
            columns.forEachIndexed { colIndex, col ->
                header.createCell(colIndex).setCellValue(col.title)
            }

            rows.forEachIndexed { rowIndex, rowModel ->
                val r = sheet.createRow(rowIndex + 1)
                columns.indices.forEach { colIndex ->
                    val value = rowModel.values.getOrNull(colIndex).orEmpty()
                    r.createCell(colIndex).setCellValue(value)
                }
            }

            // 适度自动列宽（列较多时可能略慢，但更符合“像 Excel”）
            columns.indices.forEach { sheet.autoSizeColumn(it) }

            FileOutputStream(outputFile).use { out ->
                wb.write(out)
                out.flush()
            }
        }
    }
}

