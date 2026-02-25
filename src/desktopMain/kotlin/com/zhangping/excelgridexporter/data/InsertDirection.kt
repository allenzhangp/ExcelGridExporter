package com.zhangping.excelgridexporter.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** TABLE/IMAGE 节点在批注锚点处的插入方向。 */
@Serializable
enum class InsertDirection {
    /** 向上插入（在锚点段落前） */
    @SerialName("above")
    ABOVE,

    /** 向下插入（在锚点段落后），默认 */
    @SerialName("below")
    BELOW
}
