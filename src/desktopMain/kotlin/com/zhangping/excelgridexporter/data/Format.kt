package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
data class Format(
    val type: FormatType? = null,     // NUMBER / PERCENT
    val scale: Int? = null
)

enum class FormatType {
    NUMBER,
    PERCENT
}