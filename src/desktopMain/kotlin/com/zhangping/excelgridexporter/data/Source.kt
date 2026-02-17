package com.zhangping.excelgridexporter.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Source(
    val type: SourceType,

    val field: String? = null,

    val sheet: String? = null,

    val cell: String? = null,

    val range: String? = null,

    val columns: List<Colum>? = null,

    val sheetIndex: Int? = null,

    /** EXCEL_SHEET_NAMES 必配：系统边界取值 → 取前几个 sheet，key 需与表单 systemBoundary 的 value 一致 */
    @SerialName("sheetCountByBoundary")
    val sheetCountByBoundary: Map<String, Int>? = null,

    /** EXCEL_SHEET_NAMES 可选：表单字段 key，用于读取系统边界，默认 systemBoundary */
    @SerialName("boundaryField")
    val boundaryField: String? = null,

    /** EXCEL_SHEET_NAMES 为 true 时返回 sheet 个数（与 systemBoundary 对应，如 4 或 6），否则返回 sheet 名称列表 */
    @SerialName("returnSheetCount")
    val returnSheetCount: Boolean = false
)