package com.zhangping.excelgridexporter.template

import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.apache.xmlbeans.XmlCursor
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTP
import java.io.File
import java.io.FileInputStream
import javax.xml.namespace.QName

/**
 * 从 Word 模版 .docx 中读取批注列表，供「模版批注」Tab 展示。
 * 同时解析文档正文中每条批注锚定的选中范围（commentRangeStart 到 commentRangeEnd 之间的文字）。
 */
object WordTemplateReader {

    private const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private val Q_ID = QName(W_NS, "id")

    private val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm")

    fun readComments(file: File): List<TemplateComment> {
        if (!file.exists() || !file.name.endsWith(".docx", ignoreCase = true)) return emptyList()
        FileInputStream(file).use { fis ->
            XWPFDocument(fis).use { doc ->
                val commentsPart = doc.getDocComments() ?: return emptyList()
                val comments = commentsPart.comments ?: return emptyList()
                val commentList = comments.map { c ->
                    val textFromParagraphs = c.paragraphs.joinToString("\n") { p -> p.text }.trim()
                    val commentText = textFromParagraphs.ifBlank { c.text.trim() }
                    val id = c.id ?: ""
                    TemplateComment(
                        id = id,
                        author = c.author?.trim() ?: "",
                        text = commentText,
                        date = c.date?.time?.let { dateFormat.format(it) },
                        selectedDocumentText = "", // 稍后从正文填充
                    )
                }
                val rangeTextByCommentId = collectCommentRangeTexts(doc)
                return commentList.map { tc ->
                    val rangeText = rangeTextByCommentId[tc.id]?.toString()?.trim() ?: ""
                    tc.copy(selectedDocumentText = rangeText)
                }
            }
        }
    }

    /**
     * 按文档顺序遍历正文（段落与表格单元格内段落），解析 commentRangeStart / commentRangeEnd，
     * 收集每个批注 id 对应的「选中范围」内容：文字、[图片]、[表格] 占位。
     */
    private fun collectCommentRangeTexts(doc: XWPFDocument): Map<String, StringBuilder> {
        val commentIds = doc.getDocComments()?.comments?.mapNotNull { it.id }?.toSet() ?: emptySet()
        val builders = commentIds.associateWith { StringBuilder() }
        val openIds = mutableSetOf<String>()

        fun processParagraph(ctp: CTP, inTableCell: Boolean = false) {
            var tablePrefixAdded = false
            ctp.newCursor().use { cur ->
                if (!cur.toFirstChild()) return@use
                do {
                    if (!cur.isStart) continue
                    val localName = cur.getName()?.localPart ?: continue
                    when (localName) {
                        "commentRangeStart" -> {
                            val id = cur.getAttributeText(Q_ID)
                            if (!id.isNullOrBlank()) openIds.add(id)
                        }
                        "commentRangeEnd" -> {
                            val id = cur.getAttributeText(Q_ID)
                            if (!id.isNullOrBlank()) openIds.remove(id)
                        }
                        "r" -> {
                            val runContent = runContentFromCursor(cur)
                            if (runContent.isNotEmpty() && openIds.isNotEmpty()) {
                                if (inTableCell && !tablePrefixAdded) {
                                    for (id in openIds) builders[id]?.append("[表格] ")
                                    tablePrefixAdded = true
                                }
                                for (id in openIds) builders[id]?.append(runContent)
                            }
                        }
                    }
                } while (cur.toNextSibling())
            }
        }

        for (element in doc.getBodyElements()) {
            when (element) {
                is XWPFParagraph -> processParagraph(element.getCTP(), inTableCell = false)
                is XWPFTable -> {
                    for (row in element.rows) {
                        for (cell in row.tableCells) {
                            for (para in cell.paragraphs) {
                                processParagraph(para.getCTP(), inTableCell = true)
                            }
                        }
                    }
                }
                else -> { /* 如 XWPFSDT 等暂不处理 */ }
            }
        }

        return builders
    }

    /**
     * 从当前 cursor 指向的 w:r 元素提取内容：文字 + 若有图片则追加 [图片]。
     */
    private fun runContentFromCursor(cur: XmlCursor): String {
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
}
