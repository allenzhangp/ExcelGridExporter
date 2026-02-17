package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
enum class ComputeType {
    RANK,
    MAX,
    MIN,
    SUM,
    AVG
}