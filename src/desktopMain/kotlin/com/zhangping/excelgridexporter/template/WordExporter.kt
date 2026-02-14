package com.zhangping.excelgridexporter.template

import org.apache.poi.util.Units
import org.apache.poi.xwpf.usermodel.Document
import org.apache.poi.xwpf.usermodel.ParagraphAlignment
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import javax.imageio.ImageIO

object WordExporter {
    /**
     * 导出为 .docx，并把 Excel 内嵌图片落盘到 assetsDir。
     *
     * - 每个 sheet 一节：标题 + 表格 + 图片列表
     * - 图片：落盘 + 同时嵌入 Word（便于离线查看）
     */
    fun exportDocx(
        document: EditableTemplateDocument,
        enterpriseInfo: EnterpriseInfo,
        outputFile: File,
        assetsDir: File,
    ) {
        require(outputFile.extension.equals("docx", ignoreCase = true)) { "outputFile 必须是 .docx" }
        outputFile.parentFile?.mkdirs()
        assetsDir.mkdirs()

        XWPFDocument().use { doc ->
            doc.createParagraph().apply {
                alignment = ParagraphAlignment.LEFT
            }.createRun().apply {
                isBold = true
                fontSize = 16
                setText("企业基本信息")
            }

            appendLabeled(doc, "公司名称", enterpriseInfo.companyName)
            appendLabeled(doc, "企业简介", enterpriseInfo.companyIntro)
            appendLabeled(doc, "产品名称", enterpriseInfo.productName)
            appendLabeled(doc, "产品型号", enterpriseInfo.productModel)
            appendLabeled(doc, "功能单元/产品单元", enterpriseInfo.functionalUnit)
            appendLabeled(doc, "系统边界", enterpriseInfo.systemBoundary)
            appendLabeled(doc, "碳足迹单位", enterpriseInfo.carbonFootprintUnit)
            appendLabeled(doc, "占比最大的阶段", enterpriseInfo.largestStage)
            appendLabeled(doc, "占比第二大的阶段", enterpriseInfo.secondLargestStage)
            appendLabeled(doc, "工艺流程", enterpriseInfo.processFlow)
            appendLabeled(doc, "时间边界", enterpriseInfo.timeBoundary)

            if (enterpriseInfo.processFlowImagePath.isNotBlank()) {
                val imageFile = File(enterpriseInfo.processFlowImagePath)
                if (imageFile.exists()) {
                    doc.createParagraph().createRun().apply {
                        isBold = true
                        setText("工艺流程图：")
                    }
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
            }

            if (enterpriseInfo.equipmentList.isNotEmpty()) {
                doc.createParagraph().createRun().apply {
                    isBold = true
                    setText("主要用能设备清单：")
                }
                val headers = listOf("设备名称", "设备型号", "数量", "功率", "使用时间")
                val rowCount = enterpriseInfo.equipmentList.size + 1
                val colCount = headers.size
                val table = doc.createTable(rowCount.coerceAtLeast(1), colCount.coerceAtLeast(1))
                val headerRow = table.getRow(0)
                headers.forEachIndexed { c, text -> headerRow.getCell(c).setText(text) }
                enterpriseInfo.equipmentList.forEachIndexed { idx, row ->
                    val tr = table.getRow(idx + 1)
                    tr.getCell(0).setText(row.equipmentName.ifBlank { "（空）" })
                    tr.getCell(1).setText(row.equipmentModel.ifBlank { "（空）" })
                    tr.getCell(2).setText(row.quantity.ifBlank { "（空）" })
                    tr.getCell(3).setText(row.power.ifBlank { "（空）" })
                    tr.getCell(4).setText(row.usageTime.ifBlank { "（空）" })
                }
                doc.createParagraph()
            }

            doc.createParagraph()

            val meta = doc.createParagraph().apply {
                alignment = ParagraphAlignment.LEFT
            }
            meta.createRun().apply {
                isBold = true
                fontSize = 12
                setText("源 Excel：${document.sourceFile.absolutePath}")
            }

            document.sheets.forEachIndexed { sheetIndex, sheet ->
                doc.createParagraph().also { p ->
                    p.alignment = ParagraphAlignment.LEFT
                    val run = p.createRun()
                    run.isBold = true
                    run.fontSize = 16
                    run.setText("${sheetIndex + 1}. ${sheet.name}")
                }

                exportSheetTable(doc, sheet)
                exportSummaryTableAsImageIfNeeded(doc, sheet, assetsDir)
                exportSheetImages(doc, sheet, assetsDir)
            }

            FileOutputStream(outputFile).use { out ->
                doc.write(out)
                out.flush()
            }
        }
    }

    private fun exportSummaryTableAsImageIfNeeded(doc: XWPFDocument, sheet: EditableTemplateSheet, assetsDir: File) {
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

