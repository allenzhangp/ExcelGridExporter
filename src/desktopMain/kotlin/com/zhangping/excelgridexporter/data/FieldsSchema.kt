package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

/**
 * 表单字段配置，对应 fields_config.json 根对象解析后的包装。
 * 后续可扩展 version、defaultStyle 等元数据。
 */
@Serializable
data class FieldsSchema(
    val fields: Map<String, Field> = emptyMap(),
)
