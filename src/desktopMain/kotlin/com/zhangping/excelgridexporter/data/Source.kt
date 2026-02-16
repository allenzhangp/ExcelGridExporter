package com.zhangping.excelgridexporter.data

data class Source(
    val type: SourceType,

    val field: String? = null,

    val sheet: String? = null,

    val cell: String? = null,

    val range: String? = null,

    val columns: List<Colum>? = null
)