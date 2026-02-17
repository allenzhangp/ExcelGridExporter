package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
data class Option(
    val label: String,
    val value: String
)