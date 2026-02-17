package com.zhangping.excelgridexporter

import com.zhangping.excelgridexporter.data.Field
import com.zhangping.excelgridexporter.data.FieldsSchema
import com.zhangping.excelgridexporter.data.Node
import com.zhangping.excelgridexporter.data.NodesSchema
import com.zhangping.excelgridexporter.data.TemplateSchema
import java.io.File
import java.io.InputStreamReader
import kotlinx.serialization.json.Json

/**
 * 从 classpath 资源或外部路径读取 fields_config.json、nodes_config.json，并解析为 FieldsSchema、NodesSchema。
 * 支持外部导入并可通过 [UserPreferences] 记录用户选择，下次直接打开。
 */
object ConfigLoader {

    private const val FIELDS_RESOURCE = "fields_config.json"
    private const val NODES_RESOURCE = "nodes_config.json"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private fun readResource(name: String): String? {
        return runCatching {
            javaClass.classLoader.getResourceAsStream(name)
                ?.use { stream ->
                    InputStreamReader(stream, Charsets.UTF_8).use { it.readText() }
                }
        }.getOrNull()
    }

    private fun readFile(file: File): String? {
        return runCatching {
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        }.getOrNull()
    }

    /**
     * 从 classpath 解析 fields_config.json 为 FieldsSchema。
     */
    fun loadFieldsSchema(): FieldsSchema? {
        return readResource(FIELDS_RESOURCE)?.let { text ->
            runCatching {
                val map = json.decodeFromString<Map<String, Field>>(text)
                FieldsSchema(fields = map)
            }.getOrNull()
        }
    }

    /**
     * 从指定路径解析 fields_config.json 为 FieldsSchema。
     */
    fun loadFieldsSchemaFromPath(path: String): FieldsSchema? {
        return readFile(File(path))?.let { text ->
            runCatching {
                val map = json.decodeFromString<Map<String, Field>>(text)
                FieldsSchema(fields = map)
            }.getOrNull()
        }
    }

    /**
     * 从 classpath 解析 nodes_config.json 为 NodesSchema。
     */
    fun loadNodesSchema(): NodesSchema? {
        return readResource(NODES_RESOURCE)?.let { text ->
            runCatching {
                val map = json.decodeFromString<Map<String, Node>>(text)
                NodesSchema(nodes = map)
            }.getOrNull()
        }
    }

    /**
     * 从指定路径解析 nodes_config.json 为 NodesSchema。
     */
    fun loadNodesSchemaFromPath(path: String): NodesSchema? {
        return readFile(File(path))?.let { text ->
            runCatching {
                val map = json.decodeFromString<Map<String, Node>>(text)
                NodesSchema(nodes = map)
            }.getOrNull()
        }
    }

    /**
     * 分别加载 fields 与 nodes 配置，组合为 TemplateSchema。
     */
    fun loadSchema(): TemplateSchema {
        return TemplateSchema(
            fieldsSchema = loadFieldsSchema(),
            nodesSchema = loadNodesSchema(),
        )
    }
}

/**
 * 记录用户上次选择的配置文件路径，下次启动时可直接使用。
 */
object UserPreferences {
    private const val PREFS_NODE = "com.zhangping.excelgridexporter"
    private const val KEY_FIELDS_CONFIG_PATH = "lastFieldsConfigPath"
    private const val KEY_NODES_CONFIG_PATH = "lastNodesConfigPath"

    private val prefs by lazy {
        try {
            java.util.prefs.Preferences.userRoot().node(PREFS_NODE)
        } catch (_: Exception) {
            null
        }
    }

    fun getLastFieldsConfigPath(): String? = prefs?.get(KEY_FIELDS_CONFIG_PATH, null)
    fun setLastFieldsConfigPath(path: String?) {
        if (path != null) prefs?.put(KEY_FIELDS_CONFIG_PATH, path)
        else prefs?.remove(KEY_FIELDS_CONFIG_PATH)
    }

    fun getLastNodesConfigPath(): String? = prefs?.get(KEY_NODES_CONFIG_PATH, null)
    fun setLastNodesConfigPath(path: String?) {
        if (path != null) prefs?.put(KEY_NODES_CONFIG_PATH, path)
        else prefs?.remove(KEY_NODES_CONFIG_PATH)
    }

    /** 清空已保存的配置路径（fields / nodes），下次启动将使用 classpath 内置配置。 */
    fun clear() {
        prefs?.remove(KEY_FIELDS_CONFIG_PATH)
        prefs?.remove(KEY_NODES_CONFIG_PATH)
    }
}
