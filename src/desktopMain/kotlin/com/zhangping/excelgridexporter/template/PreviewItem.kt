package com.zhangping.excelgridexporter.template

/**
 * 第三步预览中每个占位符节点的展示类型：
 * - Text：纯文本或 SELECT 的 label
 * - Table：表格（表头 + 行）
 * - Image：图片（本地路径）
 */
sealed class PreviewItem {
    data class Text(val value: String) : PreviewItem()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : PreviewItem()
    data class Image(val path: String) : PreviewItem()
}
