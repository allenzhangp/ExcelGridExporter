package com.zhangping.excelgridexporter.data

data class Compute(
    val type: ComputeType,

    val order: SortOrder? = null,

    val index: Int? = null,

    val ignoreNegative: Boolean = false,

    val nameRange: String? = null
)
