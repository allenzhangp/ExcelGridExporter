package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
data class Colum(
    val column: String,
    val format: Format? = null,
    val columnName: String? = null
)