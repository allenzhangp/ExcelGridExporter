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
    const val dialogConfirmClearEnterprise = "确定要清空所有企业信息（公司名称、企业简介、产品信息、工艺流程图、设备清单等）吗？"
    const val dialogConfirmClearTemplateComments = "确定要清空已导入的模版批注吗？"
    const val msgClearedExcel = "已清空：Excel信息"
    const val msgClearedEnterprise = "已清空：企业基本信息"
    const val msgClearedTemplateComments = "已清空：模版批注"

    fun msgImportSuccess(path: String) = "导入成功：\n$path"
    fun msgImportFailure(error: String) = "导入失败：$error"
    const val msgExportNeedExcel = "请先导入一个包含数据的 Excel。"
    const val msgExportNeedWordTemplate = "请先选择 Word 模版（第三步中「Word 模版」）。"
    const val msgExportNeedEnterprise = "企业基本信息未填写完整：\n- 公司名称、企业简介都需要填写。"
    const val msgClearedSavedConfigPaths = "已清空已保存的配置路径，将使用内置配置。"
    fun msgExportSuccess(path: String) = "导出成功：\n$path"
    fun msgExportFailure(error: String) = "导出失败：$error"

    // ---------- Tab 标签 ----------
    const val tabExcel = "Excel信息"
    const val tabEnterprise = "企业基本信息"
    const val tabTemplateComments = "模版批注"

    const val btnImportWordTemplate = "导入模版Word(待批准)"
    const val templateCommentsEmptyHint = "请点击顶部「导入模版Word(待批准)”选择 .docx 模版，将显示该文档中的全部批注。"
    const val templateCommentsSource = "模版文件："
    const val templateCommentsColumnAuthor = "作者"
    /** 批注框里的文字 */
    const val templateCommentsColumnCommentBody = "批注内容"
    /** 批注在文档中锚定的内容（文字、图片、表格等） */
    const val templateCommentsColumnContent = "锚定内容"
    const val templateCommentsColumnDate = "日期"
    /** 去重后显示重复条数，如「重复 3 条」 */
    fun templateCommentsDuplicateCount(count: Int) = "重复 $count 条"

    // ---------- 企业基本信息页 ----------
    const val enterpriseHint = "用于导出 Word 的抬头信息（会与已导入的 Excel 数据一起导出）。"
    const val enterpriseLabelCompanyName = "公司名称"
    const val enterpriseLabelCompanyIntro = "企业简介"
    const val enterpriseLabelProductName = "产品名称"
    const val enterpriseLabelProductModel = "产品型号"
    const val enterpriseLabelFunctionalUnit = "功能单元/产品单元"
    const val enterpriseLabelSystemBoundary = "系统边界"
    /** 系统边界下拉选项 */
    val systemBoundaryOptions: List<String> = listOf("从摇篮到坟墓", "从摇篮到大门")
    const val enterpriseLabelCarbonFootprintUnit = "碳足迹单位"
    /** 碳足迹单位下拉选项 */
    val carbonFootprintUnitOptions: List<String> = listOf("t(吨)", "kg(千克)", "g(克)")
    const val enterpriseLabelProcessFlow = "工艺流程"
    const val enterpriseLabelTimeBoundary = "时间边界"
    const val enterpriseLabelProcessFlowImage = "工艺流程图"
    const val enterpriseBtnSelectImage = "选择图片"
    const val enterpriseLabelEquipmentList = "主要用能设备清单"
    const val enterpriseEquipmentName = "设备名称"
    const val enterpriseEquipmentModel = "设备型号"
    const val enterpriseEquipmentQuantity = "数量"
    const val enterpriseEquipmentPower = "功率"
    const val enterpriseEquipmentUsageTime = "使用时间"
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
