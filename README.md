## ExcelGridExporter（桌面端表格编辑 + 导出 Excel）

这是一个 **Kotlin Multiplatform（KMP）+ Compose Multiplatform Desktop** 工程，用于在桌面端编辑“固定列、可增删行”的表格数据，并一键导出为 **Excel（`.xlsx`）**。

### 需求对应

- **Windows 可运行产物**：在 Windows 上通过 `jpackage` 打包生成 **`.exe`**（需在 Windows 环境执行打包任务，Compose 插件不支持跨平台直接产 Windows 包）。
- **有界面**：Compose Desktop UI。
- **固定列、行可编辑、可增删行**：界面内表格支持新增行、删除行、单元格编辑。
- **一键导出 Excel**：导出内容与界面表格一致（列顺序/列名固定）。

### 工程结构

- `src/desktopMain/kotlin/com/zhangping/excelgridexporter/`
  - `Columns.kt`：固定列定义（列名/宽度/导出顺序）
  - `RowModel.kt`：表格行数据模型
  - `ExcelExporter.kt`：Excel 导出（Apache POI）
  - `Main.kt`：Compose Desktop UI 入口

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

