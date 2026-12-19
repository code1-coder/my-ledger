# 个人记账本

基于 Java、XML 和 Android SQLite 的记账本项目。目前为「流水优先」项目骨架，预留收支记录、日期与类别筛选、月度统计及页面间传值的结构。

## 运行环境

- Android Studio
- JDK 17
- Android SDK Platform 34
- 最低支持 Android 7.0（API 24）

使用 Android Studio 打开项目根目录并等待 Gradle 同步。通过 Android Studio 选择模拟器或连接设备运行 `app`。

命令行 Debug 构建：

```powershell
./gradlew.bat assembleDebug
```

macOS 或 Linux 使用 `./gradlew assembleDebug`。

## 当前项目结构

```text
app/src/main/java/com/example/homework/
├── data/local/       SQLite 表名和数据库初始化
├── domain/ledger/    查询条件与仓库接口
├── model/            流水、类别、收支类型与月度汇总
├── ui/ledger/        首页和 RecyclerView 骨架
├── ui/entry/         新增与编辑页面入口
└── ui/report/        月度统计页面入口

app/src/main/res/layout/
├── activity_main.xml
├── activity_entry_form.xml
├── activity_monthly_report.xml
├── fragment_ledger.xml
└── item_ledger_entry.xml
```

更多边界说明见 [ARCHITECTURE.md](ARCHITECTURE.md)。

## 当前进度

- 已选择流水优先首页，建立首页 Fragment、RecyclerView 适配器和空状态布局。
- 已完成首页布局与资源阶段：加入月份导航、余额摘要、类别筛选、流水列表区和无记录空状态，RecyclerView 使用独立滚动区域。
- 建立新增 / 编辑 Activity、月度统计 Activity 的空页面入口。
- 建立金额以整数分存储的流水模型、类别模型和月度汇总模型。
- 建立 SQLite `ledger_entries` 表结构、日期索引及仓库接口。
- 已完成 SQLite Schema 阶段：固定流水表约束、日期索引和数据保留型升级入口，并添加数据库仪器测试。
- 已完成 SQLite 仓库阶段：新增 SqliteLedgerRepository，支持流水列表、详情、月度汇总及按 ID 增改删，并添加仓库仪器测试。
- 已完成当月列表阶段：LedgerFragment 使用后台线程按月份和类别查询流水，RecyclerView 通过稳定 ID 与 DiffUtil 更新，支持月份切换、类别筛选、空态和查询错误提示。
- 已完成新增表单阶段：支持收支类型、金额转分、按类型切换固定类别、日期选择、备注校验、SQLite 新增和 Activity Result 回传记录 ID；首页在返回后刷新并定位到新记录月份。
- 点击流水可按 ID 编辑原记录或确认删除。返回首页时保留月份和类别筛选，刷新流水列表和所选月份的收支摘要。
- 启用 View Binding 并添加 RecyclerView 依赖。

## 尚未实现

后续阶段包括日期筛选、月报与支出分类统计，以及设备验收。
