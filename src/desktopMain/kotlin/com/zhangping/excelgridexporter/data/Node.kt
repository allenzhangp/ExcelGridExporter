package com.zhangping.excelgridexporter.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Node(
    val type: NodeType,

    val source: Source? = null,

    val compute: Compute? = null,

    val style: Style? = null,

    val format: Format? = null,

    /** IMAGE 节点可选：插入 Word 时的图片宽度（厘米），高度按原图比例计算 */
    @SerialName("imageWidthCm")
    val imageWidthCm: Double? = null,

    /** TABLE 节点可选：是否显示序号列，默认 true；设为 false 可关闭 */
    @SerialName("tableIndexColumn")
    val tableIndexColumn: Boolean? = null,

    /** TABLE/IMAGE 节点可选：批注锚点处插入方向，默认 below。 */
    @SerialName("insertDirection")
    val insertDirection: InsertDirection? = null,

    val desc: String? = null
)
