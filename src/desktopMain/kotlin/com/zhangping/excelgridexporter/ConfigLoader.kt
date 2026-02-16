package com.zhangping.excelgridexporter

import java.io.InputStreamReader

/**
 * 从 classpath 资源读取 config.json 内容。
 * 资源文件位于 src/desktopMain/resources/config.json
 */
object ConfigLoader {

    private const val CONFIG_RESOURCE = "config.json"

    /**
     * 读取 config.json 的完整文本内容。
     * @return 文件内容，若资源不存在或读取失败则返回 null
     */
    fun readConfigText(): String? {
        return runCatching {
            javaClass.classLoader.getResourceAsStream(CONFIG_RESOURCE)
                ?.use { stream ->
                    InputStreamReader(stream, Charsets.UTF_8).use { it.readText() }
                }
        }.getOrNull()
    }
}
