package com.zhangping.excelgridexporter.template

import com.zhangping.excelgridexporter.Strings
import com.zhangping.excelgridexporter.data.Capture
import com.zhangping.excelgridexporter.data.ComputeType
import com.zhangping.excelgridexporter.data.FormValues
import com.zhangping.excelgridexporter.data.InsertDirection
import com.zhangping.excelgridexporter.data.Node
import com.zhangping.excelgridexporter.data.NodeType
import com.zhangping.excelgridexporter.data.SortOrder
import com.zhangping.excelgridexporter.data.SourceType
import com.zhangping.excelgridexporter.data.Compute
import com.zhangping.excelgridexporter.data.Format
import com.zhangping.excelgridexporter.data.FormatType
import com.zhangping.excelgridexporter.data.TemplateSchema
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.FormulaError
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.common.usermodel.PictureType
import org.apache.poi.poifs.filesystem.FileMagic
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.FormulaEvaluator
import org.apache.poi.util.Units
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.IBody
import org.apache.poi.xwpf.usermodel.ParagraphAlignment
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import javax.imageio.ImageIO
import org.apache.xmlbeans.XmlCursor
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTP
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STJcTable
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTblWidth
import javax.xml.namespace.QName
import java.math.BigInteger
import kotlin.use

object WordExporter {
    private val placeholderRegex = Regex("""\{\{(\w+)\}\}""")
    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private val Q_ID = QName(W_NS, "id")

    /**
     * 导出为 .docx：支持模版 Word + 占位符替换，或从零构建。
     *
     * - 若 [wordTemplatePath] 非空：加载该 .docx，将正文中的 `{{nodeId}}` 按 [schema].nodes 从 [formValues]/Excel 取値替换，再追加 Excel 各 sheet。
     * - 若 [wordTemplatePath] 为空：新建文档，按 [formValues] + [fieldsSchema] 追加表单块，再追加 Excel。
     */
    fun exportDocx(
        document: EditableTemplateDocument,
        formValues: FormValues,
        schema: TemplateSchema?,
        wordTemplatePath: String?,
        outputFile: File,
    ) {
        require(outputFile.extension.equals("docx", ignoreCase = true)) {
            "outputFile 必须是 .docx"
        }
        outputFile.parentFile?.mkdirs()

        val docx = if (wordTemplatePath != null) {
            val templateFile = File(wordTemplatePath)
            if (templateFile.exists()) FileInputStream(templateFile).use { XWPFDocument(it) }
            else XWPFDocument()
        } else {
            XWPFDocument()
        }

        val nodes = schema?.nodes
        if (wordTemplatePath == null || nodes == null || nodes.isEmpty()) {
            error("已选择 Word 模版，但 nodes 配置为空：请先加载/检查 nodes_config.json，并确保模板中有节点。")
        }
        replaceCommentAnchorsAndRemoveComments(docx, schema, nodes, formValues, document)
        FileOutputStream(outputFile).use { out ->
            docx.write(out)
            out.flush()
        }
    }

    /**
     * 批注锚点替换：
     * - 若某条批注的“选中范围文字”是单个占位符（如 {{companyNameCover}}），则用 nodes_config 解析出的值替换该范围文本
     * - 替换成功后移除该批注的 rangeStart/rangeEnd/commentReference，使文档中不再显示该标注
     *
     * 说明：只处理“选中范围 == 单个占位符”的场景，避免误伤正常批注。
     */
    private fun replaceCommentAnchorsAndRemoveComments(
        doc: XWPFDocument,
        schema: TemplateSchema?,
        nodes: Map<String, Node>,
        formValues: FormValues,
        excelDocument: EditableTemplateDocument,
    ) {
        val openIds = linkedSetOf<String>()
        val captures = linkedMapOf<String, Capture>()

        fun runContentFromCursor(cur: XmlCursor): String {
            return try {
                val obj = cur.getObject()
                if (obj !is CTR) return ""
                val text = obj.tList?.joinToString("") { it.stringValue } ?: ""
                val hasDrawing = !obj.drawingList.isNullOrEmpty()
                val hasPict = !obj.pictList.isNullOrEmpty()
                val imagePlaceholder = if (hasDrawing || hasPict) "[图片]" else ""
                text + imagePlaceholder
            } catch (_: Exception) {
                ""
            }
        }

        fun collectFromParagraphCtp(ctp: CTP) {
            ctp.newCursor().use { cur ->
                if (!cur.toFirstChild()) return@use
                do {
                    if (!cur.isStart) continue
                    val local = cur.name?.localPart ?: continue
                    when (local) {
                        "commentRangeStart" -> {
                            val id = cur.getAttributeText(Q_ID)?.trim().orEmpty()
                            if (id.isNotEmpty()) {
                                openIds.add(id)
                                captures.putIfAbsent(id, Capture())
                            }
                        }

                        "commentRangeEnd" -> {
                            val id = cur.getAttributeText(Q_ID)?.trim().orEmpty()
                            if (id.isNotEmpty()) openIds.remove(id)
                        }

                        "r" -> {
                            if (openIds.isEmpty()) continue
                            val runText = runContentFromCursor(cur)
                            val runCursorCopy = cur.newCursor()
                            for (id in openIds) {
                                val cap = captures.getOrPut(id) { Capture() }
                                cap.text.append(runText)
                                cap.runCursors.add(runCursorCopy.newCursor())
                            }
                            runCursorCopy.dispose()
                        }
                    }
                } while (cur.toNextSibling())
            }
        }

        // Pass 1: collect comment ranges (body + headers/footers)
        WordWalker.forEachParagraph(doc, includeHeadersFooters = true) { paragraph, _ ->
            collectFromParagraphCtp(paragraph.ctp)
        }

        // 决定哪些批注要替换：以 commentTextById（所有批注）为来源，与 captures 合并使用。
        // 规则：若批注气泡内容为单个占位符（如 {{companyNameCover}} 或 {{companyName}}），则算替换值；
        // 有 run 锚点（captures）则改 run 文本；无 run 锚点则回退到“找含 commentReference 的段落”做整段占位符替换。
        val commentTextById: Map<String, String> = runCatching {
            val commentsPart = doc.docComments ?: return@runCatching emptyMap()
            val comments = commentsPart.comments.orEmpty()
            comments.associate { c ->
                val id = c.id?.trim().orEmpty()
                val textFromParagraphs = c.paragraphs.joinToString("\n") { p -> p.text }.trim()
                val commentText = textFromParagraphs.ifBlank { c.text.trim() }.trim()
                id to commentText
            }
        }.getOrElse { emptyMap() }

        // 以 commentTextById 为来源：所有“批注内容 = 单个占位符”的都加入，不依赖 captures
        val replacementByCommentId = linkedMapOf<String, Pair<String, String>>()
        for ((commentId, commentText) in commentTextById) {
            val text = commentText.trim()
            val m = placeholderRegex.find(text)
            val isSingle = m != null && text == "{{${m.groupValues[1]}}}"
            val nodeId = m?.groupValues?.getOrNull(1)
            val node = if (nodeId != null) nodes[nodeId] else null
            if (isSingle && nodeId != null && node != null) {
                val replacement = resolveNodeValueAsString(nodeId, node, formValues, excelDocument, schema)
                replacementByCommentId[commentId] = nodeId to replacement
            }
        }

        if (replacementByCommentId.isEmpty()) return

        for ((commentId, nodeIdAndReplacement) in replacementByCommentId) {
            val (nodeId, replacement) = nodeIdAndReplacement
            val node = nodes[nodeId] ?: continue
            val runCursors = captures[commentId]?.runCursors.orEmpty()
            // 仅处理“选中占位符”的批注，无 run 锚点则不替换、不删批注
            if (runCursors.isEmpty()) continue

            val anchorCtp = runCursors.first().newCursor().use { cur ->
                cur.toParent()
                runCatching { cur.getObject() }.getOrNull() as? CTP
            } ?: continue
            val anchorParagraph = findParagraphByCtp(doc, anchorCtp)

            when (node.type) {
                NodeType.IMAGE -> {
                    if (!insertImageToWord(anchorParagraph, replacement, node)) continue
                }

                NodeType.TABLE -> {
                    if (!insertTableToWord(anchorParagraph, node, schema, formValues, excelDocument)) continue
                }

                else -> {
                    // 文本类：第一个 run 写替换值，其余清空
                    runCursors.forEachIndexed { idx, c ->
                        val obj = runCatching { c.getObject() }.getOrNull()
                        val ctr = obj as? CTR ?: return@forEachIndexed
                        while (ctr.sizeOfTArray() > 0) ctr.removeT(0)
                        val t = ctr.addNewT()
                        t.stringValue = if (idx == 0) replacement else ""
                    }
                }
            }
            removeCommentById(doc, commentId)
        }
    }

    /** 根据段落的 CTP 在正文/页眉/页脚中查找对应的 XWPFParagraph（用于批注锚点所在段落）。 */
    private fun findParagraphByCtp(doc: XWPFDocument, ctp: CTP): XWPFParagraph? {
        var found: XWPFParagraph? = null
        WordWalker.forEachParagraph(doc, includeHeadersFooters = true) { paragraph, _ ->
            if (found != null) return@forEachParagraph
            if (paragraph.ctp === ctp) found = paragraph
        }
        return found
    }

    /**
     * 仅移除指定 id 的一条批注：
     * - 删除该 id 的 commentRangeStart/commentRangeEnd（段落级）
     * - 删除该 id 的 commentReference（run 内）
     * - 从 comments 部分移除该条记录
     * 用于“替换成功后才删除该批注”，未替换成功的批注保留在文档中便于排查。
     */
    private fun removeCommentById(doc: XWPFDocument, commentId: String) {
        val id = commentId.trim().ifEmpty { return }
        WordWalker.forEachParagraph(doc, includeHeadersFooters = true) { paragraph, _ ->
            paragraph.ctp.newCursor().use { cur ->
                if (!cur.toFirstChild()) return@use
                do {
                    if (!cur.isStart) continue
                    val local = cur.name?.localPart ?: continue
                    if ((local == "commentRangeStart" || local == "commentRangeEnd") &&
                        cur.getAttributeText(Q_ID)?.trim() == id
                    ) {
                        runCatching { cur.removeXml() }
                    }
                } while (cur.toNextSibling())
            }
            paragraph.runs.forEach { run ->
                run.ctr.newCursor().use { cur ->
                    if (!cur.toFirstChild()) return@use
                    do {
                        if (!cur.isStart) continue
                        if (cur.name?.localPart == "commentReference" &&
                            cur.getAttributeText(Q_ID)?.trim() == id
                        ) {
                            runCatching { cur.removeXml() }
                        }
                    } while (cur.toNextSibling())
                }
            }
        }
        runCatching {
            val commentsPart = doc.docComments ?: return@runCatching
            commentsPart.comments?.removeIf { it.id?.trim() == id }
        }
    }

    /**
     * 构建导出预览：各 nodeId 对应的富预览项（Text/Table/Image），用于第三步预览。
     * TABLE 画表格、IMAGE 显示图片、SELECT 显示 label。
     */
    fun buildExportPreview(
        nodes: Map<String, Node>,
        formValues: FormValues,
        document: EditableTemplateDocument?,
        schema: TemplateSchema?,
    ): Map<String, PreviewItem> {
        val doc = document ?: EditableTemplateDocument(File(""), emptyList<ExcelTemplateSheet>())
        return nodes.mapValues { (nodeId, node) ->
            resolveNodeValueAsPreviewItem(nodeId, node, formValues, doc, schema)
        }
    }

    /**
     * 解析单个节点为预览项：TABLE→表格，IMAGE→图片路径，SELECT→label 文本，其余→文本。
     */
    private fun resolveNodeValueAsPreviewItem(
        nodeId: String,
        node: Node,
        formValues: FormValues,
        excelDocument: EditableTemplateDocument,
        schema: TemplateSchema?,
    ): PreviewItem {
        val source = node.source ?: return PreviewItem.Text("")
        when (node.type) {
            NodeType.TABLE -> {
                val tableContent = resolveTableContent(node, schema, formValues, excelDocument)
                if (tableContent != null) {
                    val (headers, rows) = applyTableIndexColumn(tableContent.first, tableContent.second, node)
                    return PreviewItem.Table(headers, rows)
                }
                return PreviewItem.Text("（无表格数据）")
            }

            NodeType.IMAGE -> {
                when (source.type) {
                    SourceType.FORM -> {
                        val field = source.field ?: return PreviewItem.Text("")
                        val path = formValues.getImagePath(field)
                        return if (path.isNotBlank()) PreviewItem.Image(path) else PreviewItem.Text(
                            "（未选择图片）"
                        )
                    }

                    else -> return PreviewItem.Text("")
                }
            }

            NodeType.SELECT -> {
                when (source.type) {
                    SourceType.FORM -> {
                        val field = source.field ?: return PreviewItem.Text("")
                        val raw = formValues.getText(field)
                        val label = resolveSelectLabel(schema, field, raw)
                        return PreviewItem.Text(label)
                    }

                    else -> return PreviewItem.Text(
                        resolveNodeValueAsString(
                            nodeId,
                            node,
                            formValues,
                            excelDocument,
                            schema
                        )
                    )
                }
            }

            else -> return PreviewItem.Text(
                resolveNodeValueAsString(nodeId, node, formValues, excelDocument, schema),
            )
        }
    }

    /** 根据 field 的 options 将 value 转为 label；无匹配则返回原值。 */
    private fun resolveSelectLabel(schema: TemplateSchema?, fieldKey: String, value: String): String {
        if (value.isBlank()) return value
        val field = schema?.fields?.get(fieldKey) ?: return value
        val options = field.options ?: return value
        return options.find { it.value == value }?.label ?: value
    }

    /** 节点未配置 insertDirection 或为 BELOW 时视为向下插入。 */
    private fun isInsertBelow(node: Node): Boolean =
        (node.insertDirection ?: InsertDirection.BELOW) == InsertDirection.BELOW

    /**
     * 批注锚点为 IMAGE 时：清空占位符 run，再按 insertDirection 在锚点段上/下插入图片。
     * @return true 表示已插入图片（调用方可删批注），false 表示跳过本条批注（不删批注）。
     */
    private fun insertImageToWord(anchorParagraph: XWPFParagraph?, replacement: String, node: Node): Boolean {
        if (anchorParagraph == null || replacement.isBlank()) return false
        return if (isInsertBelow(node)) {
            anchorParagraph.createRun().addCarriageReturn()
            addImageRun(anchorParagraph, replacement, node)
            true
        } else {
            val body = anchorParagraph.part as? IBody ?: return false
            val newPara = anchorParagraph.ctp.newCursor().use { cursor ->
                body.insertNewParagraph(cursor)
            } ?: return false
            addImageRun(newPara, replacement, node)
            true
        }
    }

    /**
     * 批注锚点为 TABLE 时：按 insertDirection 确定目标段落后，在该段前插入表格。
     * @return true 表示已插入表格（调用方可删批注），false 表示跳过本条批注（不删批注）。
     */
    private fun insertTableToWord(
        anchorParagraph: XWPFParagraph?,
        node: Node,
        schema: TemplateSchema?,
        formValues: FormValues,
        excelDocument: EditableTemplateDocument,
    ): Boolean {
        if (anchorParagraph == null) return false
        val targetParagraph = if (isInsertBelow(node)) {
            getOrCreateParagraphAfter(anchorParagraph)
        } else anchorParagraph
        if (targetParagraph == null) return false
        insertTableAtParagraph(targetParagraph, node, schema, formValues, excelDocument)
        return true
    }

    /**
     * 获取紧接在给定段落后的段落；若不存在则在该段落后插入新段落并返回。
     * 用于“向下插入”时确定表格应插入在谁之前（传入的 paragraph 即为该“下一段”）。
     */
    private fun getOrCreateParagraphAfter(paragraph: XWPFParagraph): XWPFParagraph? {
        val body = paragraph.part as? IBody ?: return null
        val elements = body.bodyElements
        val idx = elements.indexOf(paragraph)
        if (idx < 0) return null
        val nextParagraph = elements.drop(idx + 1).filterIsInstance<XWPFParagraph>().firstOrNull()
        if (nextParagraph != null) return nextParagraph
        return paragraph.ctp.newCursor().use { cur ->
            if (cur.toNextSibling()) body.insertNewParagraph(cur)
            else {
                cur.toEndToken()
                body.insertNewParagraph(cur)
            }
        }
    }

    /**
     * 在给定段落之前插入表格（不负责换行与目标段落选择，由调用方保证传入的 paragraph 即为插入位置前的段落）。
     */
    private fun insertTableAtParagraph(
        paragraph: XWPFParagraph,
        node: Node,
        schema: TemplateSchema?,
        formValues: FormValues,
        excelDocument: EditableTemplateDocument,
    ) {
        val raw = resolveTableContent(node, schema, formValues, excelDocument) ?: return
        val (headers, rows) = applyTableIndexColumn(raw.first, raw.second, node)
        try {
            val body = paragraph.part as? IBody ?: return
            paragraph.ctp.newCursor().use { cursor ->
                val table = body.insertNewTbl(cursor)
                setTableAlignmentCenter(table)
                setTableWidthFull(table)
                val colCount = (headers.size).coerceAtLeast(1)
                val rowCount = (rows.size + 1).coerceAtLeast(1)
                while (table.numberOfRows < rowCount) table.createRow()
                val headerRow = table.getRow(0)
                headers.forEachIndexed { c, text ->
                    val cell = headerRow.getCell(c) ?: headerRow.addNewTableCell()
                    cell.text = text
                }
                rows.forEachIndexed { r, rowValues ->
                    val tr = table.getRow(r + 1)
                    rowValues.forEachIndexed { c, text ->
                        val cell = tr.getCell(c) ?: tr.addNewTableCell()
                        cell.text = text.ifBlank { Strings.cellPlaceholderEmpty }
                    }
                    while (tr.tableCells.size < colCount) tr.addNewTableCell()
                }
            }
        } catch (_: Exception) {
            // 若 insertNewTbl 不可用则跳过
        }
    }

    /** 设置表格在页面内左右居中。 */
    private fun setTableAlignmentCenter(table: XWPFTable) {
        runCatching {
            val tblPr = table.ctTbl.tblPr ?: table.ctTbl.addNewTblPr()
            val jc = tblPr.jc ?: tblPr.addNewJc()
            jc.setVal(STJcTable.CENTER)
        }
    }

    /** 设置表格宽度为文档宽度（100%）。 */
    private fun setTableWidthFull(table: XWPFTable) {
        runCatching {
            val tblPr = table.ctTbl.tblPr ?: table.ctTbl.addNewTblPr()
            val tblW = tblPr.tblW ?: tblPr.addNewTblW()
            tblW.setType(STTblWidth.PCT)
            tblW.setW(BigInteger.valueOf(5000)) // 5000 * 1/50 = 100%
        }
    }

    /**
     * 解析 TABLE 节点的表头与行数据。FORM 从 formValues 取；EXCEL_COLUMNS 从 sheet 取。
     */
    private fun resolveTableContent(
        node: Node,
        schema: TemplateSchema?,
        formValues: FormValues,
        excelDocument: EditableTemplateDocument,
    ): Pair<List<String>, List<List<String>>>? {
        val source = node.source ?: return null
        when (source.type) {
            SourceType.FORM -> {
                val field = source.field ?: return null
                val fieldDef = schema?.fields?.get(field) ?: return null
                val columns = fieldDef.columns ?: return null
                val headers = columns.map { it.label }
                val tableRows = formValues.getTable(field)
                val rows = tableRows.map { row ->
                    columns.map { col -> row[col.key ?: col.label].orEmpty() }
                }
                return headers to rows
            }

            SourceType.EXCEL_COLUMNS -> {
                val sheetName = source.sheet ?: return null
                val sheet =
                    excelDocument.sheets.find { it.name.trim() == sheetName.trim() } ?: return null
                val columns = source.columns ?: return null
                // column 如 "h" 表示 sheet 中的第 H 列；format 中 type=NUMBER 表示小数，scale 表示保留几位
                val colIndices = columns.mapNotNull { parseColumnIndex(it.column) }
                if (colIndices.size != columns.size) return null
                val headers = columns.mapIndexed { i, col ->
                    sheet.columns.getOrNull(colIndices[i]) ?: col.column.uppercase()
                }
                val rows = sheet.rows.map { row ->
                    columns.zip(colIndices) { col, cIdx ->
                        val raw = row.values.getOrNull(cIdx).orEmpty()
                        formatCellValue(raw, col.format)
                    }
                }
                return headers to rows
            }

            SourceType.EXCEL_RANGE -> {
                // 表格按区域限制行数，如汇总 sheet 的 A1:H3：第一行为表头，其余为数据行
                val sheetName = source.sheet ?: return null
                val range = source.range ?: return null
                val xlsxFile = excelDocument.sourceFile.takeIf { it.exists() && it.isFile } ?: return null
                return readRangeTableFromXlsx(xlsxFile, sheetName, range, node.format)
            }

            SourceType.EXCEL_CELL, SourceType.EXCEL_SHEET_NAME, SourceType.EXCEL_SHEET_NAMES -> return null
        }
    }

    /** TABLE 默认加序号列；node.tableIndexColumn == false 时关闭。 */
    private fun applyTableIndexColumn(
        headers: List<String>,
        rows: List<List<String>>,
        node: Node,
    ): Pair<List<String>, List<List<String>>> {
        if (node.tableIndexColumn == false) return headers to rows
        val newHeaders = listOf("序号") + headers
        val newRows = rows.mapIndexed { i, row -> listOf("${i + 1}") + row }
        return newHeaders to newRows
    }

    /**
     * 根据 node.source 从 FormValues 或 Excel 解析出用于替换的字符串（TEXT 节点）。
     * TABLE/IMAGE 节点在此返回占位说明，实际插入在批注锚点替换（run 锚点）中处理。
     */
    private fun resolveNodeValueAsString(
        nodeId: String,
        node: Node,
        formValues: FormValues,
        excelDocument: EditableTemplateDocument,
        schema: TemplateSchema?,
    ): String {
        val source = node.source ?: return ""
        when (source.type) {
            SourceType.FORM -> {
                val field = source.field ?: return ""
                val fieldDef = schema?.fields?.get(field)
                when (node.type) {
                    NodeType.TEXT, NodeType.NUMBER, NodeType.SELECT -> {
                        val raw = formValues.getText(field)
                        // 约定：若 fields_config 中该字段是 select，则无论节点写 TEXT 还是 SELECT，都输出 label（预览/导出一致）
                        val isSelectField =
                            fieldDef?.type == "select" || !fieldDef?.options.isNullOrEmpty()
                        return if (isSelectField) resolveSelectLabel(schema, field, raw) else raw
                    }

                    NodeType.IMAGE -> return formValues.getImagePath(field)
                    NodeType.TABLE -> {
                        val rows = formValues.getTable(field)
                        if (rows.isEmpty()) return "（无表格数据）"
                        return "（表格）"
                    }

                    else -> return formValues.getText(field)
                }
            }

            SourceType.EXCEL_SHEET_NAME -> {
                val idx = source.sheetIndex ?: 0
                return excelDocument.sheets.getOrNull(idx)?.name?.trim().orEmpty()
            }

            SourceType.EXCEL_SHEET_NAMES -> {
                val boundaryValue =
                    formValues.getText(source.boundaryField ?: "systemBoundary").trim()
                val count = source.sheetCountByBoundary?.get(boundaryValue)
                    ?: source.sheetCountByBoundary?.values?.maxOrNull()
                    ?: excelDocument.sheets.size
                if (source.returnSheetCount) return count.toString()
                val suffix = source.sheetNameSuffix.orEmpty()
                val separator = source.sheetNamesSeparator ?: "、"
                return excelDocument.sheets.take(count).joinToString(separator) { it.name.trim() + suffix }
            }

            SourceType.EXCEL_RANGE, SourceType.EXCEL_COLUMNS, SourceType.EXCEL_CELL -> {
                return resolveExcelNodeAsString(node, excelDocument)
            }
        }
    }

    private fun resolveExcelNodeAsString(node: Node, document: EditableTemplateDocument): String {
        val source = node.source ?: return ""
        when (source.type) {
            SourceType.FORM, SourceType.EXCEL_SHEET_NAME, SourceType.EXCEL_SHEET_NAMES -> return "" // 已在 resolveNodeValueAsString 处理
            SourceType.EXCEL_CELL, SourceType.EXCEL_RANGE, SourceType.EXCEL_COLUMNS -> {}
        }
        val sheetName = source.sheet ?: return ""

        // 关键修复：EXCEL_CELL / EXCEL_RANGE 按 Excel 原始坐标读取。
        // EditableTemplateSheet.rows 是导入时重排后的“数据区”，无法可靠映射到如 B3/H2 这种绝对坐标。
        val xlsxFile = document.sourceFile.takeIf { it.exists() && it.isFile } ?: File("")
        when (source.type) {
            SourceType.EXCEL_CELL -> {
                val cell = source.cell ?: return ""
                val raw = if (xlsxFile.exists()) {
                    readCellFromXlsx(xlsxFile, sheetName, cell)
                } else ""
                return formatCellValue(raw, node.format)
            }

            SourceType.EXCEL_RANGE -> {
                val range = source.range ?: return ""
                val values = if (xlsxFile.exists()) {
                    readRangeValuesFromXlsx(xlsxFile, sheetName, range)
                } else emptyList()
                val compute = node.compute
                if (compute != null) {
                    if (compute.returnColumnName && compute.nameRange != null && xlsxFile.exists()) {
                        val names = readRangeValuesFromXlsx(xlsxFile, sheetName, compute.nameRange)
                        return applyComputeReturnColumnName(values, names, compute)
                    }
                    return applyCompute(values, compute)
                }
                return values.joinToString(" ").trim()
            }

            SourceType.EXCEL_COLUMNS -> {
                // EXCEL_COLUMNS（表格/拼接文本）仍沿用导入后的数据结构；若后续也需要绝对坐标，可再统一改为 POI 读取。
                val sheet = document.sheets.find { it.name.trim() == sheetName.trim() } ?: return ""
                val columns = source.columns ?: return ""
                val colIndices = columns.mapNotNull { col ->
                    parseColumnIndex(col.column)
                }
                if (colIndices.isEmpty()) return ""
                val parts = sheet.rows.map { row ->
                    colIndices.mapNotNull { c ->
                        row.values.getOrNull(c).orEmpty().takeIf { it.isNotBlank() }
                    }
                        .joinToString(" ")
                }.filter { it.isNotBlank() }
                return parts.joinToString(" ")
            }

            SourceType.FORM, SourceType.EXCEL_SHEET_NAME, SourceType.EXCEL_SHEET_NAMES -> return ""
        }
    }

    private fun readCellFromXlsx(file: File, sheetName: String, cellRef: String): String {
        FileInputStream(file).use { input ->
            XSSFWorkbook(input).use { wb ->
                val evaluator = wb.creationHelper.createFormulaEvaluator()
                val formatter = DataFormatter()
                val sheet = (0 until wb.numberOfSheets)
                    .asSequence()
                    .map { wb.getSheetAt(it) }
                    .firstOrNull { it.sheetName.trim() == sheetName.trim() }
                    ?: return ""
                val (r, c) = parseCell(cellRef) ?: return ""
                val cell = sheet.getRow(r)?.getCell(c) ?: return ""
                return formatPoiCellPreferCache(cell, formatter, evaluator)
            }
        }
    }

    private fun readRangeValuesFromXlsx(file: File, sheetName: String, rangeRef: String): List<String> {
        FileInputStream(file).use { input ->
            XSSFWorkbook(input).use { wb ->
                val evaluator = wb.creationHelper.createFormulaEvaluator()
                val formatter = DataFormatter()
                val sheet = (0 until wb.numberOfSheets)
                    .asSequence()
                    .map { wb.getSheetAt(it) }
                    .firstOrNull { it.sheetName.trim() == sheetName.trim() }
                    ?: return emptyList()
                val (start, end) = parseRange(rangeRef) ?: return emptyList()
                val out =
                    ArrayList<String>((end.first - start.first + 1) * (end.second - start.second + 1))
                for (r in start.first..end.first) {
                    val row = sheet.getRow(r)
                    for (c in start.second..end.second) {
                        val cell = row?.getCell(c)
                        out += if (cell == null) "" else formatPoiCellPreferCache(
                            cell,
                            formatter,
                            evaluator
                        )
                    }
                }
                return out
            }
        }
    }

    /**
     * 从 Excel 按区域读取为表格：第一行为表头，其余为数据行。用于 TABLE 节点 source.type=EXCEL_RANGE、range 如 A1:H3。
     */
    private fun readRangeTableFromXlsx(
        file: File,
        sheetName: String,
        rangeRef: String,
        defaultFormat: Format?,
    ): Pair<List<String>, List<List<String>>>? {
        return FileInputStream(file).use { input ->
            XSSFWorkbook(input).use { wb ->
                val evaluator = wb.creationHelper.createFormulaEvaluator()
                val formatter = DataFormatter()
                val sheet = (0 until wb.numberOfSheets)
                    .asSequence()
                    .map { wb.getSheetAt(it) }
                    .firstOrNull { it.sheetName.trim() == sheetName.trim() }
                    ?: return null
                val (start, end) = parseRange(rangeRef) ?: return null
                val headerRow = sheet.getRow(start.first) ?: return null
                val headers = (start.second..end.second).map { c ->
                    val cell = headerRow.getCell(c)
                    if (cell == null) "" else formatPoiCellPreferCache(cell, formatter, evaluator)
                }.map { formatCellValue(it, null) }
                val dataRows = mutableListOf<List<String>>()
                for (r in (start.first + 1)..end.first) {
                    val row = sheet.getRow(r)
                    val cells = (start.second..end.second).map { c ->
                        val cell = row?.getCell(c)
                        val raw = if (cell == null) "" else formatPoiCellPreferCache(cell, formatter, evaluator)
                        formatCellValue(raw, defaultFormat)
                    }
                    dataRows.add(cells)
                }
                headers to dataRows
            }
        }
    }

    /**
     * POI 读取单元格显示值：公式单元格优先取缓存计算结果，回退 evaluator。
     */
    private fun formatPoiCellPreferCache(cell: Cell, formatter: DataFormatter, evaluator: FormulaEvaluator): String {
        if (cell.cellType == CellType.FORMULA) {
            val cached = runCatching { formatPoiFormulaCellFromCache(cell, formatter) }.getOrNull()
            if (!cached.isNullOrBlank()) return cached
        }
        return runCatching { formatter.formatCellValue(cell, evaluator).orEmpty() }.getOrElse { "" }
    }

    private fun formatPoiFormulaCellFromCache(cell: Cell, formatter: DataFormatter): String {
        val style = cell.cellStyle
        return when (cell.cachedFormulaResultType) {
            CellType.NUMERIC -> formatter.formatRawCellContents(
                cell.numericCellValue,
                style.dataFormat.toInt(),
                style.dataFormatString,
            ).orEmpty()

            CellType.STRING -> cell.richStringCellValue?.string.orEmpty()
            CellType.BOOLEAN -> cell.booleanCellValue.toString()
            CellType.ERROR -> FormulaError.forInt(cell.errorCellValue.toInt()).string
            CellType.BLANK -> ""
            CellType.FORMULA -> ""
            else -> ""
        }
    }

    /**
     * returnColumnName 为 true 时：先对 source.range 的值排序，nameRange 与 range 一一对应，
     * 故对 (values, names) 按 values 同序排序后取第 index 个 name。
     */
    private fun applyComputeReturnColumnName(values: List<String>, names: List<String>, compute: Compute): String {
        if (compute.type != ComputeType.RANK && compute.type != ComputeType.MAX && compute.type != ComputeType.MIN) {
            return names.getOrNull(compute.index ?: 0)?.trim().orEmpty()
        }
        val pairs = values.zip(names).mapNotNull { (v, name) ->
            val t = parseNumberToken(v) ?: return@mapNotNull null
            Triple(v, t.number, name)
        }
        val sorted = if (compute.order == SortOrder.DESC) {
            pairs.sortedByDescending { it.second }
        } else {
            pairs.sortedBy { it.second }
        }
        val idx = (compute.index ?: 0).coerceIn(0, (sorted.size - 1).coerceAtLeast(0))
        return sorted.getOrNull(idx)?.third?.trim().orEmpty()
    }

    /**
     * 对 source.range 取出的值列表按 compute.type 排序，用 index 取第 N 个值；SUM/AVG 返回聚合值。
     */
    private fun applyCompute(values: List<String>, compute: Compute): String {
        // 注意：values 里可能带 Excel 的显示格式（如 "89.43%"）。
        // 排序/聚合用数值，但返回时优先保留原显示字符串，避免把百分号等格式信息丢掉。
        val tokens = values.mapNotNull { v ->
            val t = parseNumberToken(v) ?: return@mapNotNull null
            v to t.number
        }
        val doubles = tokens.map { it.second }
        when (compute.type) {
            ComputeType.RANK, ComputeType.MAX, ComputeType.MIN -> {
                val sorted = if (compute.order == SortOrder.DESC) {
                    tokens.sortedByDescending { it.second }
                } else {
                    tokens.sortedBy { it.second }
                }
                val idx = (compute.index ?: 0).coerceIn(0, (sorted.size - 1).coerceAtLeast(0))
                // 返回原显示值（如包含 %），而不是 number.toString()
                return sorted.getOrNull(idx)?.first?.trim().orEmpty()
            }

            ComputeType.SUM -> return doubles.sum().toString()
            ComputeType.AVG -> return if (doubles.isEmpty()) "" else (doubles.sum() / doubles.size).toString()
        }
    }

    /** 解析单单元格如 "B3" 为 (rowIndex, colIndex) 0-based。 */
    private fun parseCell(cell: String): Pair<Int, Int>? {
        val m = Regex("""([A-Z]+)(\d+)""", RegexOption.IGNORE_CASE).find(cell) ?: return null
        val (_, colStr, rowStr) = m.groupValues
        val row = (rowStr.toIntOrNull() ?: return null) - 1
        val col = parseColumnIndex(colStr) ?: return null
        return row to col
    }

    private fun parseRange(range: String): Pair<Pair<Int, Int>, Pair<Int, Int>>? {
        val m = Regex("""([A-Z]+)(\d+):([A-Z]+)(\d+)""", RegexOption.IGNORE_CASE).find(range)
            ?: return null
        val (_, col1, row1, col2, row2) = m.groupValues
        val r1 = (row1.toIntOrNull() ?: 0) - 1
        val r2 = (row2.toIntOrNull() ?: 0) - 1
        val c1 = parseColumnIndex(col1) ?: 0
        val c2 = parseColumnIndex(col2) ?: 0
        return Pair(Pair(r1, c1), Pair(r2, c2))
    }

    private fun parseColumnIndex(colStr: String): Int? {
        if (colStr.isEmpty()) return null
        var idx = 0
        for (c in colStr.uppercase()) {
            idx = idx * 26 + (c - 'A' + 1)
        }
        return idx - 1
    }

    /**
     * 按 Format 格式化单元格：NUMBER 按 scale 保留小数位（若为 0 则显示整数 0）；PERCENT 按 scale 保留小数位并加 %。
     */
    private fun formatCellValue(value: String, format: Format?): String {
        if (format == null || value.isBlank()) return value
        val scale = (format.scale ?: 2).coerceIn(0, 10)
        when (format.type) {
            FormatType.NUMBER -> {
                val d = parseNumberToken(value)?.number ?: return value
                if (d == 0.0) return "0"
                return "%.${scale}f".format(d)
            }

            FormatType.PERCENT -> {
                val token = parseNumberToken(value) ?: return value
                val percentValue = if (token.hadPercentSign) token.number else token.number * 100
                if (percentValue == 0.0) return "0%";
                return "%.${scale}f%%".format(percentValue)
            }

            null -> return value
        }
    }

    private data class NumberToken(
        val number: Double,
        val hadPercentSign: Boolean,
    )

    /**
     * 更宽松的数值解析：
     * - 支持千分位：1,234.56
     * - 支持尾随百分号：12.3%（此时 hadPercentSign=true，number=12.3）
     * - 支持前后空格
     */
    private fun parseNumberToken(raw: String): NumberToken? {
        var s = raw.trim()
        if (s.isEmpty()) return null

        var hadPercent = false
        if (s.endsWith("%")) {
            hadPercent = true
            s = s.dropLast(1).trim()
        }

        // 常见格式：千分位逗号
        s = s.replace(",", "")

        // 常见格式：括号表示负数 (123.45)
        var negative = false
        if (s.startsWith("(") && s.endsWith(")")) {
            negative = true
            s = s.drop(1).dropLast(1).trim()
        }

        val n = s.toDoubleOrNull() ?: return null
        return NumberToken(number = if (negative) -n else n, hadPercentSign = hadPercent)
    }

    /** 未配置 imageWidthCm 时图片默认宽度（厘米） */
    private const val DEFAULT_IMAGE_WIDTH_CM = 12.0

    private fun addImageRun(paragraph: XWPFParagraph, imagePath: String, node: Node) {
        val imageFile = File(imagePath)
        if (!imageFile.exists()) return
        runCatching { paragraph.alignment = ParagraphAlignment.CENTER }
        val bytes = imageFile.readBytes()
        val (w, h) = readImageSizeOrNull(bytes) ?: (800 to 600)
        val widthCm = node.imageWidthCm?.takeIf { it > 0 } ?: DEFAULT_IMAGE_WIDTH_CM
        val widthEmu = widthCm * Units.EMU_PER_CENTIMETER
        val heightEmu = if (w > 0) widthEmu * h / w else widthEmu
        val minHeightEmu = 0.1 * Units.EMU_PER_CENTIMETER
        val (widthEmuFinal, heightEmuFinal) = widthEmu to heightEmu.coerceAtLeast(minHeightEmu)
        val pictureType = runCatching {
            PictureType.valueOf(FileMagic.valueOf(bytes))
        }.getOrElse { PictureType.UNKNOWN }.takeIf { it != PictureType.UNKNOWN } ?: PictureType.PNG
        val run = paragraph.createRun()
        ByteArrayInputStream(bytes).use { input ->
            run.addPicture(input, pictureType, imageFile.name, widthEmuFinal.toInt(), heightEmuFinal.toInt())
        }
    }

    private fun readImageSizeOrNull(bytes: ByteArray): Pair<Int, Int>? {
        val img: BufferedImage = ByteArrayInputStream(bytes).use { input ->
            ImageIO.read(input) ?: return null
        }
        return img.width to img.height
    }
}

