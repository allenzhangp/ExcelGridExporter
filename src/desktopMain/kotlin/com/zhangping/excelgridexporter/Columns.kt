package com.zhangping.excelgridexporter

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 固定列定义：
 * - 列数量、列名（title）、导出顺序由这里决定
 * - UI 宽度也在这里统一管理
 */
data class ColumnDef(
    val key: String,
    val title: String,
    val width: Dp = 180.dp,
)

/**
 * 列名来自你提供的截图（Excel 表头）。
 */
val COLUMNS: List<ColumnDef> = listOf(
    ColumnDef(key = "query_params", title = "query_params", width = 220.dp),
    ColumnDef(key = "request_body", title = "request_body", width = 240.dp),
    ColumnDef(key = "devicename", title = "devicename", width = 140.dp),
    ColumnDef(key = "version", title = "version", width = 110.dp),
    ColumnDef(key = "systemversion", title = "systemversion", width = 140.dp),
    ColumnDef(key = "deviceid", title = "deviceid", width = 260.dp),
    ColumnDef(key = "client_addr", title = "client_addr", width = 140.dp),
    ColumnDef(key = "v_timestamp", title = "v_timestamp", width = 160.dp),
    ColumnDef(key = "timestamp", title = "timestamp", width = 160.dp),
    ColumnDef(key = "dt", title = "dt", width = 120.dp),
    ColumnDef(key = "hour", title = "hour", width = 90.dp),
)

