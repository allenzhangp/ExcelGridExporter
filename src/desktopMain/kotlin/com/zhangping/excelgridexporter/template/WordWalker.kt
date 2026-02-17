package com.zhangping.excelgridexporter.template

import org.apache.poi.xwpf.usermodel.IBody
import org.apache.poi.xwpf.usermodel.IBodyElement
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable

/**
 * Word 文档遍历工具：
 * - 统一遍历正文、表格（含单元格内段落及嵌套表格）、页眉/页脚
 *
 * 目标：避免 WordExporter / WordTemplateReader 等重复写遍历样板代码。
 * 表格中批注的锚点/commentReference 也依赖此遍历，故必须覆盖表格内所有段落。
 */
internal object WordWalker {

    /**
     * 遍历一组 bodyElements，回调所有段落。
     * 表格会递归处理每个单元格的 bodyElements（段落 + 嵌套表格），确保表格内批注被扫描。
     *
     * @param inTableCell 段落是否来自表格单元格（用于调用方区分语义）
     */
    fun forEachParagraphInBodyElements(
        elements: List<IBodyElement>,
        inTableCell: Boolean = false,
        block: (paragraph: XWPFParagraph, inTableCell: Boolean) -> Unit,
    ) {
        for (element in elements) {
            when (element) {
                is XWPFParagraph -> block(element, inTableCell)
                is XWPFTable -> {
                    for (row in element.rows) {
                        for (cell in row.tableCells) {
                            // 使用 IBody.bodyElements 递归：覆盖单元格内段落 + 嵌套表格，避免表格中批注漏扫
                            val cellElements = (cell as? IBody)?.bodyElements
                                ?: cell.paragraphs.map { it as IBodyElement }
                            forEachParagraphInBodyElements(cellElements, inTableCell = true, block = block)
                        }
                    }
                }
                else -> { /* 如 XWPFSDT 等暂不处理 */ }
            }
        }
    }

    /**
     * 遍历文档段落（正文 + 可选页眉/页脚 + 表格单元格内段落）。
     */
    fun forEachParagraph(
        doc: XWPFDocument,
        includeHeadersFooters: Boolean,
        block: (paragraph: XWPFParagraph, inTableCell: Boolean) -> Unit,
    ) {
        forEachParagraphInBodyElements(doc.bodyElements, inTableCell = false, block = block)
        if (!includeHeadersFooters) return

        for (header in doc.headerList) {
            forEachParagraphInBodyElements(header.bodyElements, inTableCell = false, block = block)
        }
        for (footer in doc.footerList) {
            forEachParagraphInBodyElements(footer.bodyElements, inTableCell = false, block = block)
        }
    }
}

