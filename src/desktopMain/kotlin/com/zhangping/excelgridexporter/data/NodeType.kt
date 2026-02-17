package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
enum class NodeType {
    TEXT,
    TABLE,
    IMAGE,
    SELECT,
    NUMBER,
}