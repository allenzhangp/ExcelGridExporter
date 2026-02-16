package com.zhangping.excelgridexporter.data

data class TemplateSchema(
    /** 与 config.json 的 appName 对应 */
    val appName: String,
    val version: String,
    val defaultStyle: Style? = null,
    val fields: Map<String, Field>? = null,
    val nodes: Map<String, Node>
)
