package com.zhangping.excelgridexporter.data

import org.apache.xmlbeans.XmlCursor

data class Capture(
    val text: StringBuilder = StringBuilder(),
    val runCursors: MutableList<XmlCursor> = mutableListOf(),
)
