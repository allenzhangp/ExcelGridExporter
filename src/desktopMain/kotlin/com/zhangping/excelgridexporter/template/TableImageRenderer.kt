package com.zhangping.excelgridexporter.template

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

object TableImageRenderer {
    /**
     * 把表格（列名 + 行数据）渲染为 PNG 字节。
     * 说明：
     * - 这是“截图式”导出，用于某些 sheet（如汇总）需要“表格以图片形式出现”的场景。
     * - 不是为了像素级还原 Excel 样式，只保证可读与结构清晰。
     */
    fun renderPng(
        columns: List<String>,
        rows: List<List<String>>,
        maxRows: Int = 200,
        cellWidth: Int = 160,
        rowHeight: Int = 28,
        headerHeight: Int = 32,
        padding: Int = 10,
    ): ByteArray {
        val colCount = columns.size.coerceAtLeast(1)
        val bodyRows = rows.take(maxRows)
        val rowCount = bodyRows.size + 1

        val width = padding * 2 + colCount * cellWidth
        val height = padding * 2 + headerHeight + (rowCount - 1) * rowHeight

        // 防止异常大表格导致 OOM
        require(width <= 12000 && height <= 12000) { "表格过大，无法渲染为图片（${width}x${height}）。请减少列数/行数。" }

        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)

            g.color = Color.WHITE
            g.fillRect(0, 0, width, height)

            val fontHeader = Font("SansSerif", Font.BOLD, 13)
            val fontBody = Font("SansSerif", Font.PLAIN, 12)

            // header bg
            g.color = Color(0xF2, 0xF4, 0xF7)
            g.fillRect(padding, padding, colCount * cellWidth, headerHeight)

            // grid
            g.color = Color(0xD0, 0xD5, 0xDD)
            g.stroke = BasicStroke(1f)

            val tableLeft = padding
            val tableTop = padding
            val tableRight = padding + colCount * cellWidth
            val tableBottom = padding + headerHeight + (rowCount - 1) * rowHeight

            // vertical lines
            for (c in 0..colCount) {
                val x = tableLeft + c * cellWidth
                g.drawLine(x, tableTop, x, tableBottom)
            }
            // horizontal lines
            g.drawLine(tableLeft, tableTop, tableRight, tableTop)
            g.drawLine(tableLeft, tableTop + headerHeight, tableRight, tableTop + headerHeight)
            for (r in 0 until bodyRows.size) {
                val y = tableTop + headerHeight + (r + 1) * rowHeight
                g.drawLine(tableLeft, y, tableRight, y)
            }
            g.drawLine(tableLeft, tableBottom, tableRight, tableBottom)

            // header text
            g.font = fontHeader
            g.color = Color(0x11, 0x18, 0x27)
            for (c in 0 until colCount) {
                val text = columns.getOrNull(c).orEmpty()
                drawClippedText(
                    g = g,
                    text = text,
                    x = tableLeft + c * cellWidth,
                    y = tableTop,
                    w = cellWidth,
                    h = headerHeight,
                    inset = 6,
                )
            }

            // body text
            g.font = fontBody
            g.color = Color(0x11, 0x18, 0x27)
            for (r in bodyRows.indices) {
                val row = bodyRows[r]
                for (c in 0 until colCount) {
                    val text = row.getOrNull(c).orEmpty()
                    drawClippedText(
                        g = g,
                        text = text,
                        x = tableLeft + c * cellWidth,
                        y = tableTop + headerHeight + r * rowHeight,
                        w = cellWidth,
                        h = rowHeight,
                        inset = 6,
                    )
                }
            }
        } finally {
            g.dispose()
        }

        val baos = ByteArrayOutputStream()
        ImageIO.write(image, "png", baos)
        return baos.toByteArray()
    }

    private fun drawClippedText(
        g: java.awt.Graphics2D,
        text: String,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        inset: Int,
    ) {
        val clipped = text.replace("\n", " ").trim()
        val fm = g.fontMetrics
        val maxWidth = (w - inset * 2).coerceAtLeast(1)
        val drawText = ellipsize(fm, clipped, maxWidth)

        val textX = x + inset
        val textY = y + (h + fm.ascent - fm.descent) / 2

        val oldClip = g.clip
        g.clip = java.awt.Rectangle(x, y, w, h)
        try {
            g.drawString(drawText, textX, textY)
        } finally {
            g.clip = oldClip
        }
    }

    private fun ellipsize(fm: java.awt.FontMetrics, text: String, maxWidth: Int): String {
        if (fm.stringWidth(text) <= maxWidth) return text
        val ellipsis = "…"
        if (fm.stringWidth(ellipsis) > maxWidth) return ""

        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            val candidate = text.substring(0, mid) + ellipsis
            if (fm.stringWidth(candidate) <= maxWidth) lo = mid else hi = mid - 1
        }
        return text.substring(0, lo) + ellipsis
    }
}

