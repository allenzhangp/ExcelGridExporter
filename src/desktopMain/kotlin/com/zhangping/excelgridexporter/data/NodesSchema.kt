package com.zhangping.excelgridexporter.data

import kotlinx.serialization.Serializable

/**
 * Word 占位符节点配置，对应 nodes_config.json 根对象解析后的包装。
 * 后续可扩展 version、defaultStyle 等元数据。
 */
@Serializable
data class NodesSchema(
    val nodes: Map<String, Node> = emptyMap(),
)
