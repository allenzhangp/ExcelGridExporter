package com.zhangping.excelgridexporter.data

/**
 * 用户输入按 fields_config 的 field key 存储。
 * - 文本/下拉：textValues[fieldKey]
 * - 图片：imagePaths[fieldKey] 为本地路径
 * - 表格：tables[fieldKey] 为行列表，每行为列 key → 值
 */
data class FormValues(
    val textValues: Map<String, String> = emptyMap(),
    val imagePaths: Map<String, String> = emptyMap(),
    val tables: Map<String, List<Map<String, String>>> = emptyMap(),
) {
    fun setText(key: String, value: String): FormValues =
        copy(textValues = textValues + (key to value))

    fun setImagePath(key: String, path: String): FormValues =
        copy(imagePaths = imagePaths + (key to path))

    fun setTable(key: String, rows: List<Map<String, String>>): FormValues =
        copy(tables = tables + (key to rows))

    fun getText(key: String): String = textValues[key].orEmpty()
    fun getImagePath(key: String): String = imagePaths[key].orEmpty()
    fun getTable(key: String): List<Map<String, String>> = tables[key].orEmpty()

    companion object {
        /**
         * 根据 FieldsSchema 初始化空槽位，保证每个 field key 都有对应存储。
         */
        fun fromFieldsSchema(fieldsSchema: FieldsSchema?): FormValues {
            val fields = fieldsSchema?.fields ?: return FormValues()
            var textValues = emptyMap<String, String>()
            var imagePaths = emptyMap<String, String>()
            var tables = emptyMap<String, List<Map<String, String>>>()
            fields.forEach { (fieldKey, field) ->
                when (field.type) {
                    "text", "select" -> textValues = textValues + (fieldKey to "")
                    "image" -> imagePaths = imagePaths + (fieldKey to "")
                    "table" -> tables = tables + (fieldKey to emptyList())
                    else -> textValues = textValues + (fieldKey to "")
                }
            }
            return FormValues(textValues = textValues, imagePaths = imagePaths, tables = tables)
        }
    }
}
