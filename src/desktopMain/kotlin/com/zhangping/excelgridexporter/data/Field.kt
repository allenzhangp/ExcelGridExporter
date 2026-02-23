package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

@Serializable
data class Field(
    /** 字段 key，表格列配置中用于绑定（如 equipmentName、model） */
    val key: String? = null,
    val label: String,
    val type: String,
    val options: List<Option>? = null,
    val columns: List<Field>? = null,
    /** type 为 text 时可选：输入框占位提示文案 */
    val placeholder: String? = null,
)