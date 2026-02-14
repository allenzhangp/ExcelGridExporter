package com.zhangping.excelgridexporter.template

import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.Sheet
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.xssf.usermodel.XSSFClientAnchor
import org.apache.poi.xssf.usermodel.XSSFDrawing
import org.apache.poi.xssf.usermodel.XSSFPicture
import org.apache.poi.xssf.usermodel.XSSFShape
import org.apache.poi.xssf.usermodel.XSSFShapeGroup
import org.apache.poi.xssf.usermodel.XSSFSheet
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileInputStream
import java.util.Locale

object ExcelTemplateReader {
    fun readXlsx(file: File): ExcelTemplateDocument {
        require(file.extension.equals("xlsx", ignoreCase = true)) { "只支持 .xlsx：${file.name}" }
        require(file.exists()) { "文件不存在：${file.absolutePath}" }
        require(file.isFile) { "不是文件：${file.absolutePath}" }

        FileInputStream(file).use { input ->
            XSSFWorkbook(input).use { wb ->
                val formatter = DataFormatter(Locale.CHINA)
                val evaluator = wb.creationHelper.createFormulaEvaluator()

                val sheets = (0 until wb.numberOfSheets).map { idx ->
                    val sheet: XSSFSheet = wb.getSheetAt(idx)
                    val mergedResolver = MergedCellResolver(sheet)

                    val usedRowIndexes = collectUsedRowIndexes(sheet, formatter, evaluator, mergedResolver)
                    val (headerRowIndex, maxColExclusive) = detectHeaderAndColumnCount(
                        sheet = sheet,
                        usedRowIndexes = usedRowIndexes,
                        formatter = formatter,
                        evaluator = evaluator,
                        mergedResolver = mergedResolver,
                    )

                    val columns = if (headerRowIndex == null || maxColExclusive == 0) {
                        emptyList()
                    } else {
                        (0 until maxColExclusive).map { col ->
                            val text = readCellText(
                                sheet = sheet,
                                rowIndex = headerRowIndex,
                                colIndex = col,
                                formatter = formatter,
                                evaluator = evaluator,
                                mergedResolver = mergedResolver,
                            ).trim()
                            if (text.isNotEmpty()) text else "列${col + 1}"
                        }
                    }

                    val rows = if (headerRowIndex == null || maxColExclusive == 0) {
                        emptyList()
                    } else {
                        usedRowIndexes
                            .filter { it > headerRowIndex }
                            .map { rowIndex ->
                                (0 until maxColExclusive).map { colIndex ->
                                    readCellText(
                                        sheet = sheet,
                                        rowIndex = rowIndex,
                                        colIndex = colIndex,
                                        formatter = formatter,
                                        evaluator = evaluator,
                                        mergedResolver = mergedResolver,
                                    )
                                }
                            }
                    }

                    val images = extractImages(sheet)

                    ExcelTemplateSheet(
                        name = sheet.sheetName,
                        columns = columns,
                        rows = rows,
                        images = images,
                    )
                }

                return ExcelTemplateDocument(
                    sourceFile = file,
                    sheets = sheets,
                )
            }
        }
    }

    private fun collectUsedRowIndexes(
        sheet: Sheet,
        formatter: DataFormatter,
        evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator,
        mergedResolver: MergedCellResolver,
    ): List<Int> {
        val last = sheet.lastRowNum
        if (last < 0) return emptyList()
        val used = mutableListOf<Int>()
        for (r in sheet.firstRowNum..last) {
            val row = sheet.getRow(r) ?: continue
            // 避免因为“样式/格式化到很远的列”导致 lastCellNum 巨大、全是空列
            val candidateCols = row.cellIterator().asSequence().map { it.columnIndex }.distinct().toList()
            val hasValue = candidateCols.any { c ->
                readCellText(sheet, r, c, formatter, evaluator, mergedResolver).isNotBlank()
            }
            if (hasValue) used.add(r)
        }
        return used
    }

    private fun detectHeaderAndColumnCount(
        sheet: Sheet,
        usedRowIndexes: List<Int>,
        formatter: DataFormatter,
        evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator,
        mergedResolver: MergedCellResolver,
    ): Pair<Int?, Int> {
        if (usedRowIndexes.isEmpty()) return null to 0
        val headerRowIndex = usedRowIndexes.first()
        // 只以“非空内容”推断最后一列，避免拖出大量空列
        val maxColExclusive = usedRowIndexes.maxOfOrNull { rowIndex ->
            lastNonBlankColExclusive(sheet, rowIndex, formatter, evaluator, mergedResolver)
        } ?: 0
        return headerRowIndex to maxColExclusive
    }

    private fun lastNonBlankColExclusive(
        sheet: Sheet,
        rowIndex: Int,
        formatter: DataFormatter,
        evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator,
        mergedResolver: MergedCellResolver,
    ): Int {
        val row = sheet.getRow(rowIndex) ?: return 0
        var max = 0
        row.cellIterator().asSequence().forEach { cell ->
            val col = cell.columnIndex
            if (readCellText(sheet, rowIndex, col, formatter, evaluator, mergedResolver).isNotBlank()) {
                max = maxOf(max, col + 1)
            }
        }
        return max
    }

    private fun readCellText(
        sheet: Sheet,
        rowIndex: Int,
        colIndex: Int,
        formatter: DataFormatter,
        evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator,
        mergedResolver: MergedCellResolver,
    ): String {
        val row = sheet.getRow(rowIndex) ?: return ""
        val cell = row.getCell(colIndex)
        if (cell != null) {
            return formatter.formatCellValue(cell, evaluator).orEmpty()
        }

        val mergedTopLeft = mergedResolver.topLeftOf(rowIndex, colIndex) ?: return ""
        val tlRow = sheet.getRow(mergedTopLeft.first) ?: return ""
        val tlCell = tlRow.getCell(mergedTopLeft.second) ?: return ""
        return formatter.formatCellValue(tlCell, evaluator).orEmpty()
    }

    private fun extractImages(sheet: XSSFSheet): List<ExcelTemplateImage> {
        val drawing: XSSFDrawing? = sheet.relations.filterIsInstance<XSSFDrawing>().firstOrNull()
            ?: sheet.drawingPatriarch
        val shapes = drawing?.shapes.orEmpty()

        val result = mutableListOf<ExcelTemplateImage>()
        var index = 0
        for (shape in flattenShapes(shapes)) {
            val picture = shape as? XSSFPicture ?: continue
            val data = picture.pictureData ?: continue
            val ext = data.suggestFileExtension().ifBlank { "bin" }
            val anchor = picture.anchor as? XSSFClientAnchor
            val cellAnchor = anchor?.let {
                ExcelCellAnchor(
                    row1 = it.row1,
                    col1 = it.col1.toInt(),
                    row2 = it.row2,
                    col2 = it.col2.toInt(),
                )
            }

            result += ExcelTemplateImage(
                indexInSheet = index++,
                extension = ext,
                anchor = cellAnchor,
                bytes = data.data,
            )
        }
        return result
    }

    private fun flattenShapes(shapes: List<XSSFShape>): List<XSSFShape> {
        val out = ArrayList<XSSFShape>(shapes.size)
        fun visit(shape: XSSFShape) {
            out += shape
            val group = shape as? XSSFShapeGroup ?: return
            childrenOf(group).forEach { visit(it) }
        }
        shapes.forEach { visit(it) }
        return out
    }

    @Suppress("UNCHECKED_CAST")
    private fun childrenOf(group: XSSFShapeGroup): List<XSSFShape> {
        // 不同 POI 版本的 API 略有差异，这里用反射拿到子 shape 列表，避免编译期耦合。
        val m = group.javaClass.methods.firstOrNull { it.name == "getShapes" && it.parameterCount == 0 }
            ?: return emptyList()
        val raw = m.invoke(group) as? List<*> ?: return emptyList()
        return raw.filterIsInstance<XSSFShape>()
    }

    private class MergedCellResolver(sheet: Sheet) {
        private val cellToTopLeft: Map<Long, Pair<Int, Int>>

        init {
            val map = HashMap<Long, Pair<Int, Int>>(256)
            for (i in 0 until sheet.numMergedRegions) {
                val region: CellRangeAddress = sheet.getMergedRegion(i) ?: continue
                val topLeft = region.firstRow to region.firstColumn
                for (r in region.firstRow..region.lastRow) {
                    for (c in region.firstColumn..region.lastColumn) {
                        map[keyOf(r, c)] = topLeft
                    }
                }
            }
            cellToTopLeft = map
        }

        fun topLeftOf(row: Int, col: Int): Pair<Int, Int>? = cellToTopLeft[keyOf(row, col)]

        private fun keyOf(row: Int, col: Int): Long = (row.toLong() shl 32) or (col.toLong() and 0xFFFFFFFFL)
    }
}

