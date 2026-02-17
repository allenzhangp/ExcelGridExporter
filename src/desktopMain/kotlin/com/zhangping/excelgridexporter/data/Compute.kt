package com.zhangping.excelgridexporter.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Compute(
    val type: ComputeType,

    val order: SortOrder? = null,

    val index: Int? = null,

    val ignoreNegative: Boolean = false,

    /** 列名区域（如 B1:G1），与 range 同行数/列数对应；用于 RANK/MAX/MIN 时按排名取列名 */
    val nameRange: String? = null,

    /** 为 true 时返回排名对应列的列名（需配 nameRange），否则返回值 */
    @SerialName("returnColumnName")
    val returnColumnName: Boolean = false
)
