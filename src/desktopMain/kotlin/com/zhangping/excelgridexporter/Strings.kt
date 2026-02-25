package com.zhangping.excelgridexporter

/**
 * 界面文案统一管理，便于维护与多语言切换。
 * Main.kt 中所有用户可见文字均由此处提供。
 */
object Strings {
    // ---------- App / 窗口 ----------
    const val appTitle = "ExcelGridExporter"

    // ---------- 检查更新 ----------
    const val btnCheckUpdate = "检查更新"
    const val btnCheckingUpdate = "检查中…"
    const val msgUpdateAlreadyLatest = "当前已是最新版本。"
    fun msgUpdateNewVersion(version: String) = "发现新版本 v$version，可直接下载或打开发布页查看。"
    fun msgUpdateError(msg: String) = "检查更新失败：$msg"
    const val btnUpdateDownload = "直接下载"
    const val btnUpdateDownloading = "下载中…"
    const val btnUpdateOpenPage = "打开发布页"
    fun msgUpdateDownloadSuccess(path: String) = "已保存到：\n$path"
    fun msgUpdateDownloadFailure(err: String) = "下载失败：$err"
    const val fileChooserSaveUpdate = "选择保存位置"
    /** 下载进度文案，[total] 为 null 时只显示已下载大小 */
    fun downloadProgressText(downloaded: Long, total: Long?): String {
        val mb = 1024.0 * 1024.0
        val dMb = downloaded / mb
        return if (total != null && total > 0) {
            val tMb = total / mb
            val pct = (100.0 * downloaded / total).toInt()
            "%.2f MB / %.2f MB (%d%%)".format(dMb, tMb, pct)
        } else "%.2f MB".format(dMb)
    }

    // ---------- 按钮 ----------
    const val btnImportExcel = "导入Excel"
    const val btnImporting = "导入中…"
    const val btnExporting = "导出中…"
    const val btnOk = "知道了"

    // ---------- 对话框 ----------
    const val dialogTitleHint = "提示"

    fun msgImportSuccess(path: String) = "导入成功：\n$path"
    fun msgImportFailure(error: String) = "导入失败：$error"
    const val msgExportNeedExcel = "请先导入一个包含数据的 Excel。"
    const val msgExportNeedWordTemplate = "请先选择 Word 模版（第三步中「Word 模版」）。"
    const val msgClearedSavedConfigPaths = "已清空已保存的配置路径，将使用内置配置。"
    fun msgExportSuccess(path: String) = "导出成功：\n$path"
    fun msgExportFailure(error: String) = "导出失败：$error"

    // ---------- 企业基本信息页 ----------
    const val enterpriseHint = "用于导出 Word 的抬头信息（会与已导入的 Excel 数据一起导出）。"
    const val enterpriseBtnSelectImage = "选择图片"
    const val enterpriseBtnAddRow = "新增一行"

    // ---------- Excel 信息页 ----------
    const val excelInfoEmptyHint = "点击右上角“导入Excel”开始。"
    const val excelInfoNoSheet = "没有可用的 sheet。"
    fun excelInfoSheetsTitle(count: Int) = "Sheets（$count）"
    fun excelInfoCurrentSheet(name: String, colCount: Int, rowCount: Int, imageCount: Int) =
        "当前：$name（列 $colCount，行 $rowCount，图片 $imageCount）"
    const val excelInfoNoTableData = "（该 sheet 未解析到表格数据）"
    fun excelInfoColumnLabel(index: Int) = "列${index + 1}"
    /** 空单元格占位提示，便于区分“未填写”与“有内容” */
    const val cellPlaceholderEmpty = "（空）"

    // ---------- 文件选择器 ----------
    const val fileChooserOpenExcel = "选择 Excel（.xlsx）"
    const val fileChooserExcelFilterDesc = "Excel (*.xlsx)"
    const val fileChooserSaveWord = "导出为 Word（.docx）"
    const val fileChooserWordFilterDesc = "Word (*.docx)"
    const val fileChooserOpenImage = "选择工艺流程图"
    const val fileChooserImageFilterDesc = "图片 (*.png, *.jpg, *.jpeg, *.gif, *.bmp)"
    const val fileChooserOpenWordTemplate = "选择模版 Word"
    const val fileChooserWordTemplateFilterDesc = "Word 模版 (*.docx)"

    /** 导出 Word 默认文件名前缀，后缀为时间戳 + .docx */
    fun defaultWordFileName(timestamp: String) = "export_$timestamp.docx"

    // ---------- 向导步骤 ----------
    const val wizardStep1Title = "第一步：表单配置"
    const val wizardStep2Title = "第二步：导入 Excel"
    const val wizardStep3Title = "第三步：预览与导出 Word"
    const val wizardStep1Hint = "加载 fields_config.json，填写表单内容。支持从外部选择配置文件，选择后将记住路径。"
    const val wizardStep2Hint = "导入 Excel 文件，查看并校验数据。"
    const val wizardStep3Hint = "加载 nodes_config.json，预览将要导出的 Word 内容，确认后可导出。"
    const val btnPrevStep = "上一步"
    const val btnNextStep = "下一步"
    const val btnExportWordStep = "导出 Word"
    const val btnSelectFieldsConfig = "选择 fields_config.json"
    const val btnSelectNodesConfig = "选择 nodes_config.json"
    const val wizardFieldsConfigSource = "表单配置来源："
    const val wizardNodesConfigSource = "节点配置来源："
    const val wizardUsingBuiltIn = "（使用内置）"
    const val btnClearSavedConfigPaths = "清空已保存的配置路径"
    const val wizardPreviewTitle = "导出预览"
    const val wizardPreviewEmpty = "请先完成第一步、第二步并加载 nodes 配置。"
    const val fileChooserFieldsConfig = "选择 fields_config.json"
    const val fileChooserNodesConfig = "选择 nodes_config.json"
    const val fileChooserJsonFilterDesc = "JSON (*.json)"
}
