package com.zhangping.excelgridexporter

/**
 * 界面文案统一管理，便于维护与多语言切换。
 * Main.kt 中所有用户可见文字均由此处提供。
 */
object Strings {
    // ---------- App / 窗口 ----------
    const val appTitle = "ExcelGridExporter"

    // ---------- 顶部栏标题 ----------
    const val topBarTitleExcel = "Excel信息（导入并校验）"
    const val topBarTitleEnterprise = "企业基本信息"

    // ---------- 按钮 ----------
    const val btnClearData = "清空数据"
    const val btnImportExcel = "导入Excel"
    const val btnImporting = "导入中…"
    const val btnExportWord = "导出Word"
    const val btnExporting = "导出中…"
    const val btnConfirm = "确认"
    const val btnCancel = "取消"
    const val btnOk = "知道了"

    // ---------- 对话框 ----------
    const val dialogTitleHint = "提示"
    const val dialogTitleConfirmClear = "确认清空"
    const val dialogConfirmClearExcel = "确定要清空当前已导入的 Excel 信息吗？"
    const val dialogConfirmClearEnterprise = "确定要清空企业名称和企业基本信息吗？"
    const val msgClearedExcel = "已清空：Excel信息"
    const val msgClearedEnterprise = "已清空：企业基本信息"

    fun msgImportSuccess(path: String) = "导入成功：\n$path"
    fun msgImportFailure(error: String) = "导入失败：$error"
    const val msgExportNeedExcel = "请先导入一个包含数据的 Excel。"
    const val msgExportNeedEnterprise = "企业基本信息未填写完整：\n- 企业名称、企业基本信息都需要填写。"
    fun msgExportSuccess(path: String, assetsPath: String) = "导出成功：\n$path\n图片已保存到：\n$assetsPath"
    fun msgExportFailure(error: String) = "导出失败：$error"

    // ---------- Tab 标签 ----------
    const val tabExcel = "Excel信息"
    const val tabEnterprise = "企业基本信息"

    // ---------- 企业基本信息页 ----------
    const val enterpriseHint = "用于导出 Word 的抬头信息（会与已导入的 Excel 数据一起导出）。"
    const val enterpriseLabelName = "企业名称"
    const val enterpriseLabelBasicInfo = "企业基本信息"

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

    /** 导出 Word 默认文件名前缀，后缀为时间戳 + .docx */
    fun defaultWordFileName(timestamp: String) = "export_$timestamp.docx"
}
