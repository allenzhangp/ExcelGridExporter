## ExcelGridExporter（桌面端表格编辑 + 导出 Excel）

这是一个 **Kotlin Multiplatform（KMP）+ Compose Multiplatform Desktop** 工程，用于在桌面端编辑“固定列、可增删行”的表格数据，并一键导出为 **Excel（`.xlsx`）**。

同时支持“模版 Excel 分析”：
- 读取一个包含多个 sheet 的 `.xlsx`
- 按 sheet 分类提取 **列名 + 行数据**
- 提取 sheet 内嵌 **图片** 并在导出时落盘
- 将所有 sheet 数据导出为 **Word（`.docx`）**，并将图片同时嵌入 Word 便于查看
- 支持在界面中维护 **企业基本信息**（企业名称/企业基本信息），并写入导出的 Word 文档头部

### 需求对应

- **Windows 可运行产物**：在 Windows 上通过 `jpackage` 打包生成 **`.exe`**（需在 Windows 环境执行打包任务，Compose 插件不支持跨平台直接产 Windows 包）。
- **有界面**：Compose Desktop UI。
- **固定列、行可编辑、可增删行**：界面内表格支持新增行、删除行、单元格编辑。
- **一键导出 Excel**：导出内容与界面表格一致（列顺序/列名固定）。
- **模版 Excel → Word**：通过工具按钮选择模版 `.xlsx` 并导出 `.docx`，图片落盘到同目录的 `*_assets/`。
- **企业基本信息**：在“企业基本信息”页签录入后，导出的 Word 会包含对应内容。

### 工程结构

- `src/desktopMain/kotlin/com/zhangping/excelgridexporter/`
  - `Columns.kt`：固定列定义（列名/宽度/导出顺序）
  - `RowModel.kt`：表格行数据模型
  - `ExcelExporter.kt`：Excel 导出（Apache POI）
  - `Main.kt`：Compose Desktop UI 入口
  - `template/`
    - `ExcelTemplateReader.kt`：模版 Excel 读取（多 sheet / 合并单元格 / 图片提取）
    - `WordExporter.kt`：Word（.docx）导出 + 图片落盘
    - `ExcelTemplateModels.kt`：模版数据模型（含可编辑版本）
    - `TableImageRenderer.kt`：表格渲染为 PNG（用于“汇总”等需要截图式表格的场景）

### 本机运行（macOS / Windows / Linux）

```bash
./gradlew run
```

### Windows 打包生成 .exe

在 **Windows** 上执行：

```bat
gradlew packageExe
```

产物默认在：

- `build/compose/binaries/main/exe/`

### 说明

- 导出使用 Apache POI 生成 `.xlsx`，保存路径使用 Swing 的“保存文件”对话框选择。
- 如需调整固定列（列名/数量/顺序），修改 `Columns.kt` 中的 `COLUMNS`。
- 模版 Excel 的“表头行”目前默认取 **每个 sheet 的第一行非空行** 作为列名；如后续你的模版规则更复杂（多行表头、分块表格等），建议把规则固化成可配置策略。
  - 为避免出现大量空列，列数会按“最后一个非空单元格”推断（不再使用 `lastCellNum`）。

