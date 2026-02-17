## ExcelGridExporter（桌面端表格编辑 + 导出 Excel）

这是一个 **Kotlin Multiplatform（KMP）+ Compose Multiplatform Desktop** 工程，用于在桌面端编辑“固定列、可增删行”的表格数据，并一键导出为 **Excel（`.xlsx`）**。

同时支持“模版 Excel 分析”：
- 读取一个包含多个 sheet 的 `.xlsx`
- 按 sheet 分类提取 **列名 + 行数据**
- 提取 sheet 内嵌 **图片** 并在导出时落盘
- 将所有 sheet 数据导出为 **Word（`.docx`）**，并将图片同时嵌入 Word 便于查看
- **Config 驱动**：`config.json` 定义 `fields`（表单字段）和 `nodes`（Word 占位符数据源）；企业信息 Tab 由 config.fields 动态渲染表单，用户输入存入 FormValues；导出时若选择 Word 模版，则按 `{{nodeId}}` 从 nodes + FormValues/Excel 取値替换（文本/表格/图片），支持 RANK 等计算

### 需求对应

- **Windows 可运行产物**：在 Windows 上通过 `jpackage` 打包生成 **`.exe`**（需在 Windows 环境执行打包任务，Compose 插件不支持跨平台直接产 Windows 包）。
- **有界面**：Compose Desktop UI。
- **固定列、行可编辑、可增删行**：界面内表格支持新增行、删除行、单元格编辑。
- **一键导出 Excel**：导出内容与界面表格一致（列顺序/列名固定）。
- **模版 Excel → Word**：通过工具按钮选择模版 `.xlsx` 并导出 `.docx`，图片落盘到同目录的 `*_assets/`。
- **企业基本信息**：在“企业基本信息”页签由 config.fields 驱动录入（文本/下拉/图片/表格），数据存入 FormValues；导出 Word 时可选模版 .docx，正文中的 `{{nodeId}}` 按 config.nodes 从 FormValues 或 Excel 取値替换（含 TABLE/IMAGE 插入与 RANK 等计算）。

### 工程结构

- `src/desktopMain/kotlin/com/zhangping/excelgridexporter/`
  - `Columns.kt`：固定列定义（列名/宽度/导出顺序）
  - `RowModel.kt`：表格行数据模型
  - `ExcelExporter.kt`：Excel 导出（Apache POI）
  - `Main.kt`：Compose Desktop UI 入口
  - `ConfigLoader.kt`：解析 `config.json` → TemplateSchema（fields、nodes）
  - `EnterpriseInfoTab.kt`：企业信息 Tab，由 schema.fields + FormValues 驱动表单
  - `data/`：TemplateSchema、Field、Node、Source、FormValues、Style、Compute 等（与 config 结构一致）
  - `template/`
    - `ExcelTemplateReader.kt`：模版 Excel 读取（多 sheet / 合并单元格 / 图片提取）
    - `WordExporter.kt`：Word 导出（支持模版 + `{{nodeId}}` 替换：TEXT/TABLE/IMAGE，RANK 等）
    - `ExcelTemplateModels.kt`：模版数据模型（含可编辑版本）
    - `TableImageRenderer.kt`：表格渲染为 PNG（用于“汇总”等需要截图式表格的场景）
  - `resources/config.json`：应用配置（fields、nodes），驱动表单与 Word 占位符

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
- **config.json**：定义 `fields`（表单字段：text/select/image/table 及 columns）和 `nodes`（Word 占位符：type、source FORM/EXCEL_RANGE/EXCEL_COLUMNS、style、compute 如 RANK）。Word 模版中写 `{{nodeId}}`，导出时按 nodes 从 FormValues 或 Excel 取値并替换（表格、图片会插入到占位符位置）。

