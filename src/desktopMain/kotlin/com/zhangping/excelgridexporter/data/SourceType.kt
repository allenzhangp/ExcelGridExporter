package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
enum class SourceType {
    FORM,
    EXCEL_CELL,
    EXCEL_RANGE,
    EXCEL_COLUMNS,
    /** 按 sheetIndex 取单个 sheet 名称 */
    EXCEL_SHEET_NAME,
    /** 根据表单 systemBoundary 与 sheetCountByBoundary 取前 N 个 sheet 名称（逗号分隔） */
    EXCEL_SHEET_NAMES
}