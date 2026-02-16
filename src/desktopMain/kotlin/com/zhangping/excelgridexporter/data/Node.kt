package com.zhangping.excelgridexporter.data

data class Node(
    val type: NodeType,

    val source: Source? = null,

    val compute: Compute? = null,

    val style: Style? = null,

    val format: Format? = null
)
