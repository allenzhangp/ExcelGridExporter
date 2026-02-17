package com.zhangping.excelgridexporter.data

/**
 * 组合 fields 与 nodes 配置，供调用方统一使用。
 * 不直接对应单一 JSON，由 ConfigLoader 分别加载 FieldsSchema、NodesSchema 后组合而成。
 */
data class TemplateSchema(
    val fieldsSchema: FieldsSchema?,
    val nodesSchema: NodesSchema?,
) {
    /** 便捷属性：表单字段映射，与 schema.fields 调用兼容 */
    val fields: Map<String, Field>?
        get() = fieldsSchema?.fields

    /** 便捷属性：占位符节点映射，与 schema.nodes 调用兼容 */
    val nodes: Map<String, Node>?
        get() = nodesSchema?.nodes
}
