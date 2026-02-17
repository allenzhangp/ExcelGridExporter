package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
data class Style(
    val fontFamily: String? = null,
    val fontSize: Int? = null,
    val bold: Boolean? = null,
    val color: String? = null,
    val align: String? = null
)