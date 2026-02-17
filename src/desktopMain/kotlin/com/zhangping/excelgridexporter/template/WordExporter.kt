package com.zhangping.excelgridexporter.template

import com.zhangping.excelgridexporter.data.Capture
import com.zhangping.excelgridexporter.data.ComputeType
import com.zhangping.excelgridexporter.data.Field
import com.zhangping.excelgridexporter.data.FieldsSchema
import com.zhangping.excelgridexporter.data.FormValues
import com.zhangping.excelgridexporter.data.Node
import com.zhangping.excelgridexporter.data.NodeType
import com.zhangping.excelgridexporter.data.SortOrder
import com.zhangping.excelgridexporter.data.SourceType
import com.zhangping.excelgridexporter.data.Compute
import com.zhangping.excelgridexporter.data.Format
import com.zhangping.excelgridexporter.data.FormatType
import com.zhangping.excelgridexporter.data.TemplateSchema
import com.zhangping.excelgridexporter.template.PreviewItem
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DataFormatter
import org.apache.poi.ss.usermodel.FormulaError
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.util.Units
import org.apache.poi.xwpf.usermodel.Document
import org.apache.poi.xwpf.usermodel.ParagraphAlignment
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.apache.poi.xwpf.usermodel.XWPFTableCell
import org.apache.poi.xwpf.usermodel.XWPFRun
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.IBody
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
import javax.xml.namespace.QName

object WordExporter {
    private val placeholderRegex = Regex("""\{\{(\w+)\}\}""")
    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private val Q_ID = QName(W_NS, "id")

    /**
     * 导出为 .docx：支持模版 Word + 占位符替换，或从零构建。
     *
     * - 若 [wordTemplatePath] 非空：加载该 .docx，将正文中的 `{{nodeId}}` 按 [schema].nodes 从 [formValues]/Excel 取値替换，再追加 Excel 各 sheet。
     * - 若 [wordTemplatePath] 为空：新建文档，按 [formValues] + [fieldsSchema] 追加表单块，再追加 Excel。
     * - 图片落盘到 [assetsDir] 并嵌入 Word。
     */
    fun exportDocx(
        document: EditableTemplateDocument,
        formValues: FormValues,
        schema: TemplateSchema?,
        wordTemplatePath: String?,
        outputFile: File,
        assetsDir: File,
    ) {
        require(outputFile.extension.equals("docx", ignoreCase = true)) {
            "outputFile 必须是 .docx"
        }
        outputFile.parentFile?.mkdirs()
        assetsDir.mkdirs()

        val docx = if (wordTemplatePath != null) {
            val templateFile = File(wordTemplatePath)
            if (templateFile.exists()) FileInputStream(templateFile).use { XWPFDocument(it) }
            else XWPFDocument()
        } else {
            XWPFDocument()
        }


        val nodes = schema?.nodes
        if (wordTemplatePath != null && (nodes == null || nodes.isEmpty())) {
            error("已选择 Word 模版，但 nodes 配置为空：请先加载/检查 nodes_config.json，并确保模板中的 {{nodeId}} 在 nodes 中有定义。")
        }
        if (wordTemplatePath != null && nodes != null && nodes.isNotEmpty()) {
            // 先处理“批注锚点占位符”：把选中范围（如 {{nodeId}}）替换为值，并移除批注标记
            replaceCommentAnchorsAndRemoveComments(docx, schema, nodes, formValues, document)
            replacePlaceholders(docx, schema, nodes, formValues, document)
            // 使用模版时不再在文档末尾追加“源 Excel”和 sheet 表格/图片
        } else {
            appendFormValuesBlock(docx, formValues, schema?.fieldsSchema)
            docx.createParagraph()
            val meta = docx.createParagraph().apply { alignment = ParagraphAlignment.LEFT }
            meta.createRun().apply {
                isBold = true
                fontSize = 12
                setText("源 Excel：${document.sourceFile.absolutePath}")
            }
            document.sheets.forEachIndexed { sheetIndex, sheet ->
                docx.createParagraph().also { p ->
                    p.alignment = ParagraphAlignment.LEFT
                    val run = p.createRun()
                    run.isBold = true
                    run.fontSize = 16
                    run.setText("${sheetIndex + 1}. ${sheet.name}")
                }
                exportSheetTable(docx, sheet)
                exportSummaryTableAsImageIfNeeded(docx, sheet, assetsDir)
                exportSheetImages(docx, sheet, assetsDir)
            }
        }

        // 导出最终文档：移除所有批注标记与批注内容，避免右侧出现 {{nodeId}} 标注气泡
        // 不再统一删除所有批注：仅删除“已成功替换”的批注，未替换成功的批注保留在导出文档中便于排查

        FileOutputStream(outputFile).use { out ->
            docx.write(out)
            out.flush()
        }

    }

    /**
     * 遍历文档正文与表格单元格中的段落，将占位符 {{nodeId}} 替换为 nodes 解析出的内容（文本/表格/图片）。
     */
    private fun replacePlaceholders(
        doc: XWPFDocument,
        schema: TemplateSchema?,
        nodes: Map<String, Node>,
        formValues: FormValues,
        excelDocument: EditableTemplateDocument,
    ) {
        val replacements = nodes.mapValues { (nodeId, node) ->
            resolveNodeValueAsString(nodeId, node, formValues, excelDocument, schema)
        }
        // 关键：正文 + 页眉/页脚都要替换，否则模板放在 header/footer 的 {{nodeId}} 会遗漏。
        WordWalker.forEachParagraph(doc, includeHeadersFooters = true) { paragraph, _ ->
            val paraText = paragraph.text?.trim().orEmpty()
            val singleMatch = placeholderRegex.find(paraText)
            val isSinglePlaceholder = singleMatch != null &&
                    paraText == "{{${singleMatch.groupValues[1]}}}"
            val nodeId = singleMatch?.groupValues?.get(1)
            val node = if (nodeId != null) nodes[nodeId] else null
            if (isSinglePlaceholder && node != null && node.type == NodeType.TABLE) {
                // 不删除锚点：保留占位符，直接换行插入表格
                insertTableAfterParagraph(doc, paragraph, nodeId!!, node, schema, formValues, excelDocument)
            } else {
                replaceInParagraph(paragraph, replacements, nodes, doc)
            }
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

            if (runCursors.isNotEmpty()) {
                val anchorCtp = runCursors.first().newCursor().use { cur ->
                    cur.toParent()
                    runCatching { cur.getObject() }.getOrNull() as? CTP
                } ?: continue
                val anchorParagraph = findParagraphByCtp(doc, anchorCtp)

                when (node.type) {
                    NodeType.IMAGE -> {
                        // 批注锚点为 IMAGE 时：嵌入图片，不写路径文字
                        runCursors.forEachIndexed { _, c ->
                            val obj = runCatching { c.getObject() }.getOrNull()
                            val ctr = obj as? CTR ?: return@forEachIndexed
                            while (ctr.sizeOfTArray() > 0) ctr.removeT(0)
                            ctr.addNewT().stringValue = ""
                        }
                        if (replacement.isNotBlank() && anchorParagraph != null) {
                            addImageRun(anchorParagraph, replacement, node.style)
                        }
                    }
                    NodeType.TABLE -> {
                        // 批注锚点为 TABLE 时：不删除锚点，换行后在段落后插入表格
                        if (anchorParagraph != null) {
                            insertTableAfterParagraph(doc, anchorParagraph, nodeId, node, schema, formValues, excelDocument)
                        }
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
            } else {
                val paragraph = findParagraphContainingCommentReference(doc, commentId) ?: continue
                when (node.type) {
                    NodeType.TABLE -> insertTableAfterParagraph(doc, paragraph, nodeId, node, schema, formValues, excelDocument)
                    NodeType.IMAGE -> if (replacement.isNotBlank()) {
                        replaceInParagraph(paragraph, mapOf(nodeId to replacement), nodes, doc)
                    } else Unit
                    else -> replaceInParagraph(paragraph, mapOf(nodeId to replacement), nodes, doc)
                }
            }
            // 仅删除本批注：替换已成功，便于导出后通过残留批注排查未替换项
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
     * 在正文/页眉/页脚中查找包含指定批注 id 的 commentReference 的段落（用于无 run 锚点时的回退替换）。
     */
    private fun findParagraphContainingCommentReference(doc: XWPFDocument, commentId: String): XWPFParagraph? {
        var found: XWPFParagraph? = null
        WordWalker.forEachParagraph(doc, includeHeadersFooters = true) { paragraph, _ ->
            if (found != null) return@forEachParagraph
            val hasRef = paragraph.runs.any { run ->
                run.ctr.newCursor().use { cur ->
                    if (!cur.toFirstChild()) return@use false
                    do {
                        if (!cur.isStart) continue
                        if (cur.name?.localPart == "commentReference" &&
                            cur.getAttributeText(Q_ID)?.trim() == commentId
                        ) {
                            return@use true
                        }
                    } while (cur.toNextSibling())
                    false
                }
            }
            if (hasRef) found = paragraph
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
                    return PreviewItem.Table(tableContent.first, tableContent.second)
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

    /**
     * 在段落后换行插入表格（用于 TABLE 节点占位符）。不删除批注锚点，仅在其后换行再插表。
     */
    private fun insertTableAfterParagraph(
        doc: XWPFDocument, paragraph: XWPFParagraph, nodeId: String,
        node: Node, schema: TemplateSchema?,
        formValues: FormValues, excelDocument: EditableTemplateDocument,
    ) {
        val (headers, rows) = resolveTableContent(node, schema, formValues, excelDocument)
            ?: return
        try {
            val body = paragraph.part as? IBody ?: return
            // 先换行，再在段落后插入表格
            paragraph.createRun().addBreak()
            paragraph.ctp.newCursor().use { cursor ->
                // 光标移到段落的下一兄弟元素前，insertNewTbl 会在此位置插入表格
                if (!cursor.toNextSibling()) {
                    // 无下一兄弟时（如文档末尾段落），移到段落结束位置后插入
                    cursor.toEndToken()
                }
                val table = body.insertNewTbl(cursor)
                setTableAlignmentCenter(table)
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
                        cell.text = text.ifBlank { "（空）" }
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

    /**
     * 根据 node.source 从 FormValues 或 Excel 解析出用于替换的字符串（TEXT 节点）。
     * TABLE/IMAGE 节点在此返回占位说明，实际插入在 replaceInParagraph 中处理。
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
                return excelDocument.sheets.take(count).joinToString("、") { it.name.trim() }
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
                        val idx = applyComputeIndex(values, compute)
                        return names.getOrNull(idx)?.trim().orEmpty()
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

    private fun readRangeValuesFromXlsx(
        file: File,
        sheetName: String,
        rangeRef: String
    ): List<String> {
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
    private fun formatPoiCellPreferCache(
        cell: org.apache.poi.ss.usermodel.Cell,
        formatter: DataFormatter,
        evaluator: org.apache.poi.ss.usermodel.FormulaEvaluator,
    ): String {
        if (cell.cellType == CellType.FORMULA) {
            val cached = runCatching { formatPoiFormulaCellFromCache(cell, formatter) }.getOrNull()
            if (!cached.isNullOrBlank()) return cached
        }
        return runCatching { formatter.formatCellValue(cell, evaluator).orEmpty() }.getOrElse { "" }
    }

    private fun formatPoiFormulaCellFromCache(
        cell: org.apache.poi.ss.usermodel.Cell,
        formatter: DataFormatter,
    ): String {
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

    /** 对 RANK/MAX/MIN 返回排序后的取值索引（用于按索引取列名）。 */
    private fun applyComputeIndex(values: List<String>, compute: Compute): Int {
        val tokens = values.mapNotNull { v ->
            val t = parseNumberToken(v) ?: return@mapNotNull null
            v to t.number
        }
        when (compute.type) {
            ComputeType.RANK, ComputeType.MAX, ComputeType.MIN -> {
                val sorted = if (compute.order == SortOrder.DESC) {
                    tokens.sortedByDescending { it.second }
                } else {
                    tokens.sortedBy { it.second }
                }
                return (compute.index ?: 0).coerceIn(0, (sorted.size - 1).coerceAtLeast(0))
            }
            else -> return 0
        }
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

    private fun replaceInParagraph(
        paragraph: XWPFParagraph,
        replacements: Map<String, String>,
        nodes: Map<String, Node>,
        doc: XWPFDocument,
    ) {
        val fullText = paragraph.text ?: return
        if (!placeholderRegex.containsMatchIn(fullText)) return
        val matches = placeholderRegex.findAll(fullText).toList()
        if (matches.isEmpty()) return
        val firstNodeId = matches.first().groupValues[1]
        val firstNode = nodes[firstNodeId]
        val style = firstNode?.style
        clearParagraphRuns(paragraph)
        var lastEnd = 0
        for (match in matches) {
            val nodeId = match.groupValues[1]
            val value = replacements[nodeId].orEmpty()
            val node = nodes[nodeId]
            if (node?.type == NodeType.IMAGE && value.isNotBlank()) {
                val textBefore = fullText.substring(lastEnd, match.range.first)
                if (textBefore.isNotEmpty()) {
                    paragraph.createRun().setText(textBefore)
                }
                // 不删除锚点：保留占位符，换行后插入图片
                paragraph.createRun().setText(fullText.substring(match.range.first, match.range.last + 1))
                paragraph.createRun().addBreak()
                addImageRun(paragraph, value, style)
                lastEnd = match.range.last + 1
            } else {
                // 文本占位符：先输出前面一段文字，再输出替换值（下面统一处理）
                val textBefore = fullText.substring(lastEnd, match.range.first)
                if (textBefore.isNotEmpty()) {
                    paragraph.createRun().setText(textBefore)
                }
                val run = paragraph.createRun()
                run.setText(value)
                node?.style?.let { applyStyle(run, it) }
                lastEnd = match.range.last + 1
            }
        }
        if (lastEnd < fullText.length) {
            paragraph.createRun().setText(fullText.substring(lastEnd))
        }
    }

    private fun addImageRun(
        paragraph: XWPFParagraph,
        imagePath: String,
        style: com.zhangping.excelgridexporter.data.Style?
    ) {
        val imageFile = File(imagePath)
        if (!imageFile.exists()) return
        val bytes = imageFile.readBytes()
        val ext = imageFile.extension.lowercase()
        val (w, h) = readImageSizeOrNull(bytes) ?: (800 to 600)
        val maxW = 600
        val scale = if (w > maxW) maxW.toDouble() / w else 1.0
        val ew = (w * scale).toInt().coerceAtLeast(1)
        val eh = (h * scale).toInt().coerceAtLeast(1)
        paragraph.createRun().addBreak()
        val run = paragraph.createRun()
        style?.let { applyStyle(run, it) }
        ByteArrayInputStream(bytes).use { input ->
            run.addPicture(
                input,
                pictureTypeOf(ext),
                imageFile.name,
                Units.toEMU(ew.toDouble()),
                Units.toEMU(eh.toDouble()),
            )
        }
    }

    private fun clearParagraphRuns(paragraph: XWPFParagraph) {
        while (paragraph.runs.isNotEmpty()) {
            paragraph.removeRun(0)
        }
    }

    private fun applyStyle(run: XWPFRun, style: com.zhangping.excelgridexporter.data.Style) {
        style.fontSize?.let { run.fontSize = it }
        style.bold?.let { run.isBold = it }
    }

    /**
     * 无 Word 模版时：按 fieldsSchema 顺序追加表单内容（文本/下拉/图片/表格）。
     */
    private fun appendFormValuesBlock(
        doc: XWPFDocument,
        formValues: FormValues,
        fieldsSchema: FieldsSchema?
    ) {
        val fields = fieldsSchema?.fields ?: return
        doc.createParagraph().apply {
            alignment = ParagraphAlignment.LEFT
        }.createRun().apply {
            isBold = true
            fontSize = 16
            setText("表单信息")
        }
        fields.forEach { (fieldKey, field) ->
            when (field.type) {
                "text" -> appendLabeled(doc, field.label, formValues.getText(fieldKey))
                "select" -> {
                    val raw = formValues.getText(fieldKey)
                    val label = field.options?.find { it.value == raw }?.label ?: raw
                    appendLabeled(doc, field.label, label)
                }

                "image" -> {
                    val path = formValues.getImagePath(fieldKey)
                    if (path.isNotBlank()) {
                        doc.createParagraph().createRun().apply {
                            isBold = true
                            setText("${field.label}：")
                        }
                        appendImageFromPath(doc, path)
                    }
                }

                "table" -> appendFormTable(
                    doc,
                    field.label,
                    field.columns,
                    formValues.getTable(fieldKey)
                )

                else -> appendLabeled(doc, field.label, formValues.getText(fieldKey))
            }
        }
        doc.createParagraph()
    }

    private fun appendImageFromPath(doc: XWPFDocument, imagePath: String) {
        if (imagePath.isBlank()) return
        val imageFile = File(imagePath)
        if (!imageFile.exists()) return
        val bytes = imageFile.readBytes()
        val ext = imageFile.extension.lowercase()
        val (w, h) = readImageSizeOrNull(bytes) ?: (800 to 600)
        val maxW = 600
        val scale = if (w > maxW) maxW.toDouble() / w else 1.0
        val ew = (w * scale).toInt().coerceAtLeast(1)
        val eh = (h * scale).toInt().coerceAtLeast(1)
        val picRun = doc.createParagraph().createRun()
        ByteArrayInputStream(bytes).use { input ->
            picRun.addPicture(
                input,
                pictureTypeOf(ext),
                imageFile.name,
                Units.toEMU(ew.toDouble()),
                Units.toEMU(eh.toDouble()),
            )
        }
        doc.createParagraph()
    }

    private fun appendFormTable(
        doc: XWPFDocument,
        title: String,
        columns: List<Field>?,
        rows: List<Map<String, String>>
    ) {
        val cols = columns ?: return
        if (cols.isEmpty() || rows.isEmpty()) return
        doc.createParagraph().createRun().apply {
            isBold = true
            setText("$title：")
        }
        val headers = cols.map { it.label }
        val colCount = headers.size.coerceAtLeast(1)
        val rowCount = rows.size + 1
        val table = doc.createTable(rowCount.coerceAtLeast(1), colCount)
        val headerRow = table.getRow(0)
        headers.forEachIndexed { c, text -> headerRow.getCell(c).setText(text) }
        rows.forEachIndexed { r, rowMap ->
            val tr = table.getRow(r + 1)
            cols.forEachIndexed { c, col ->
                val cell = tr.getCell(c)
                val key = col.key ?: col.label
                cell.setText(rowMap[key].orEmpty().ifBlank { "（空）" })
            }
        }
        doc.createParagraph()
    }

    private fun exportSummaryTableAsImageIfNeeded(
        doc: XWPFDocument,
        sheet: EditableTemplateSheet,
        assetsDir: File
    ) {
        if (!sheet.name.contains("汇总")) return
        if (sheet.columns.isEmpty()) return

        val fileName = "${sanitizeForFileName(sheet.name)}_table.png"
        val outFile = File(assetsDir, fileName)

        val pngBytes = TableImageRenderer.renderPng(
            columns = sheet.columns.toList(),
            rows = sheet.rows.map { it.values.toList() },
        )
        outFile.writeBytes(pngBytes)

        doc.createParagraph().createRun().apply {
            isBold = true
            setText("汇总表格截图（PNG）")
        }

        val (w, h) = readImageSizeOrNull(pngBytes) ?: (1200 to 800)
        val maxW = 600
        val scale = if (w > maxW) maxW.toDouble() / w else 1.0
        val ew = (w * scale).toInt().coerceAtLeast(1)
        val eh = (h * scale).toInt().coerceAtLeast(1)

        val picRun = doc.createParagraph().createRun()
        ByteArrayInputStream(pngBytes).use { input ->
            picRun.addPicture(
                input,
                Document.PICTURE_TYPE_PNG,
                outFile.name,
                Units.toEMU(ew.toDouble()),
                Units.toEMU(eh.toDouble()),
            )
        }
        doc.createParagraph()
    }

    private fun exportSheetTable(doc: XWPFDocument, sheet: EditableTemplateSheet) {
        if (sheet.columns.isEmpty()) {
            doc.createParagraph().createRun().setText("（无表格数据）")
            return
        }

        val rowCount = sheet.rows.size + 1
        val colCount = sheet.columns.size
        val table = doc.createTable(rowCount.coerceAtLeast(1), colCount.coerceAtLeast(1))

        // header
        val header = table.getRow(0)
        for (c in 0 until colCount) {
            header.getCell(c).setText(sheet.columns[c])
        }

        // body
        sheet.rows.forEachIndexed { idx, row ->
            val tr = table.getRow(idx + 1)
            for (c in 0 until colCount) {
                tr.getCell(c).setText(row.values.getOrNull(c).orEmpty())
            }
        }

        doc.createParagraph() // spacing
    }

    private fun exportSheetImages(
        doc: XWPFDocument,
        sheet: EditableTemplateSheet,
        assetsDir: File,
    ) {
        if (sheet.images.isEmpty()) return

        doc.createParagraph().createRun().apply {
            isBold = true
            setText("图片（共 ${sheet.images.size} 张）")
        }

        sheet.images.forEach { img ->
            val safeSheet = sanitizeForFileName(sheet.name)
            val anchor = img.anchor?.let { "r${it.row1}c${it.col1}" } ?: "no_anchor"
            val fileName = "${safeSheet}_${anchor}_${img.indexInSheet}.${img.extension}"
            val outFile = File(assetsDir, fileName)
            outFile.writeBytes(img.bytes)

            val p = doc.createParagraph().apply {
                alignment = ParagraphAlignment.LEFT
            }
            val run = p.createRun()
            run.setText(" - $fileName")

            // 嵌入到 word（做一个宽度上限，避免撑爆版式）
            val (w, h) = readImageSizeOrNull(img.bytes) ?: (800 to 600)
            val maxW = 600
            val scale = if (w > maxW) maxW.toDouble() / w else 1.0
            val ew = (w * scale).toInt().coerceAtLeast(1)
            val eh = (h * scale).toInt().coerceAtLeast(1)

            val picRun = doc.createParagraph().createRun()
            ByteArrayInputStream(img.bytes).use { input ->
                picRun.addPicture(
                    input,
                    pictureTypeOf(img.extension),
                    outFile.name,
                    Units.toEMU(ew.toDouble()),
                    Units.toEMU(eh.toDouble()),
                )
            }

            doc.createParagraph() // spacing
        }
    }

    private fun pictureTypeOf(extension: String): Int {
        return when (extension.lowercase()) {
            "png" -> Document.PICTURE_TYPE_PNG
            "jpg", "jpeg" -> Document.PICTURE_TYPE_JPEG
            "gif" -> Document.PICTURE_TYPE_GIF
            "bmp" -> Document.PICTURE_TYPE_BMP
            "tiff", "tif" -> Document.PICTURE_TYPE_TIFF
            "wmf" -> Document.PICTURE_TYPE_WMF
            "emf" -> Document.PICTURE_TYPE_EMF
            else -> Document.PICTURE_TYPE_PNG // 尽量兜底（多数情况 bytes 仍是 PNG）
        }
    }

    private fun readImageSizeOrNull(bytes: ByteArray): Pair<Int, Int>? {
        val img: BufferedImage = ByteArrayInputStream(bytes).use { input ->
            ImageIO.read(input) ?: return null
        }
        return img.width to img.height
    }

    private fun appendLabeled(doc: XWPFDocument, label: String, value: String) {
        doc.createParagraph().createRun().apply {
            isBold = true
            setText("$label：")
        }
        doc.createParagraph().createRun().setText(value.ifBlank { "（未填写）" })
    }

    private fun sanitizeForFileName(raw: String): String =
        raw.replace(Regex("""[\\/:*?"<>|]"""), "_").take(80)
}

