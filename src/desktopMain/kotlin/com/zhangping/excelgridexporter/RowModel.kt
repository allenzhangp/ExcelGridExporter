package com.zhangping.excelgridexporter

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.util.UUID

/**
 * 一行数据：每一列一个可编辑字符串。
 *
 * 说明：
 * - `id` 用于 Compose 列表稳定 key，避免增删行导致输入焦点/状态错乱
 * - `values.size` 永远与 `COLUMNS.size` 对齐
 */
class RowModel(
    val id: String = UUID.randomUUID().toString(),
    initialValues: List<String> = List(COLUMNS.size) { "" },
) {
    val values: SnapshotStateList<String> = mutableStateListOf<String>().apply {
        addAll(initialValues.take(COLUMNS.size))
        while (size < COLUMNS.size) add("")
    }
}

