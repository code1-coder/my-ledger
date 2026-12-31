# 项目架构

项目使用 Java、XML、View Binding 和本地 SQLite，首页采用流水优先布局。页面层负责展示和处理交互，通过仓库接口读取和修改数据。

## 分层结构

`com.example.homework`

- `ui` 放页面、列表适配器与交互。`MainActivity` 承载 `LedgerFragment`，`EntryFormActivity` 作为新增和编辑入口，`MonthlyReportActivity` 承载月报。LedgerFragment 在后台线程查询当月流水并在主线程更新视图，Adapter 仅绑定记录和回调稳定 ID。
- `domain.ledger` 定义查询条件和 `LedgerRepository` 接口。界面可依赖接口，不需要知道 SQLite 游标和 SQL。
- `data.local` 保存数据库、表名常量和 SqliteLedgerRepository。仓库负责明确列投影、selectionArgs、Cursor 关闭、模型映射及增改删和月度聚合。
- `model` 保存流水、类别、收支类型、月度汇总与支出构成模型。金额统一使用分。

## 包与界面文件

| 路径 | 用途 |
|---|---|
| `ui/ledger` | 首页、流水列表和 RecyclerView 适配器 |
| `ui/entry` | 新增与编辑记录 |
| `ui/report` | 选择月份、加载月报及展示收支和支出构成 |
| `domain/ledger` | 查询筛选与存储接口 |
| `data/local` | SQLite 表定义和数据库版本 |
| `model` | 跨页面和数据层共用的类型 |
| `res/layout/fragment_ledger.xml` | 首页 RecyclerView |
| `res/layout/bottom_navigation.xml` | 首页和月报共用的底部导航 |
| `res/layout/header_ledger.xml` | 首页标题、记账入口和月份导航 |
| `res/layout/summary_ledger.xml` | 月度摘要及月报入口 |
| `res/layout/filters_ledger.xml` | 日期、类别筛选和查询状态 |
| `res/layout/item_ledger_entry.xml` | 单条流水外观 |
| `res/values/strings.xml` | 首页标题、摘要、筛选和空状态文案 |
| `res/values/styles.xml` | 首页类别筛选 Chip 的最小触控尺寸 |
| `res/layout/activity_entry_form.xml` | 新增及编辑共用表单，编辑时提供删除入口 |
| `res/layout/activity_monthly_report.xml` | 月份导航、收支对比、支出构成和加载状态 |
| `res/layout/item_expense_category.xml` | 支出类别名称、小计、占比和横条 |

## 数据约定

SQLite 表为 `ledger_entries`。主键 `_id` 使用 INTEGER，自增。类型取 `income` 或 `expense`。金额存为正整数分，收入和支出由类型区分。类别与类型对应。日期按 `YYYY-MM-DD` 存储，备注可空。数据库版本 2 增加类别与日期复合索引，用于类别等值加日期范围的查询。新建库建立两个索引，版本 1 升级保留流水。升级 SQL 与版本号由 `SQLiteOpenHelper` 在同一事务中提交，任一步失败时回滚。

新增与编辑共用 `EntryFormActivity`。显式 Intent 在新增时传入可选日期，在编辑时只传流水 ID。`EntryFormViewModel` 在后台通过 `LedgerRepository` 回查、保存或删除流水，并在配置变更时保留任务结果。类别下拉列表根据收支类型提供对应类别。表单日期以斜线显示，提交到模型的日期仍为 `YYYY-MM-DD`。表单区分操作成功与记录已不存在，并通过 Activity Result 回传操作类型及流水 ID。

编辑、删除或记录失效后，`LedgerFragment` 保留当前月份、日期和类别，重查列表并用 DiffUtil 更新。查询失败时显示错误提示和不可用金额，可重新加载当前条件。新增结果回查失败时保留待定位的流水 ID，重试或视图重建后用这个 ID 继续回查。

`LedgerFilter` 包含必需的月份和可选的日期、类别。仓库用月初（含）到下月月初（不含）限定范围，再以 AND 追加日期和类别等值条件。条件值通过 `selectionArgs` 绑定。首页独立调用 `getMonthlySummary(month)` 查询所选整月的收入、支出与结余。

`LedgerFragment` 保存月份、日期和类别 ID，重建时恢复选项。月份箭头清除日期并保留类别，选中异月日期会同步月份。类别 Chip 的 tag 使用 SQLite 存储的稳定类别 ID，从「记一笔」进入时通过 `EXTRA_ENTRY_DATE` 预填已选日期。

## 首页滚动

`LedgerFragment` 用 `ConcatAdapter` 将标题与月份导航、月度摘要、筛选及流水行放进同一个 RecyclerView。三个页头区域分别使用 `HeaderLedgerBinding`、`SummaryLedgerBinding` 和 `FiltersLedgerBinding` 绑定，避免放大字体时单个页头过高。页头有独立的负数 ID，流水行保留 SQLite 的正整数 ID，由 `LedgerEntryAdapter` 更新。同日流水首行显示中文日期及当日笔数。首页和月报共用 `bottom_navigation.xml`，新增入口通过首页 Fragment 的 Activity Result 启动表单，统计入口携带首页当前月份。Fragment 销毁视图时解除列表适配器并清除 Binding 引用。

## 月报查询与刷新

首页通过显式 Intent 的 `EXTRA_MONTH` 将当前月份传给 `MonthlyReportActivity`。月报每次打开或切换月份都在后台调用 `LedgerRepository.getMonthlyReport(month)`，页面重建后按之前浏览的月份重查。月份切换会略过之前月份的异步结果。

仓库复用首页摘要的月初含、下月月初不含的范围。单次 SQL 将当月收入聚合为一行，并按稳定类别 ID 聚合支出。仓库以分类小计累加得到总支出，再以收入减支出得到结余。分类按小计降序排列，小计相同按类别 ID 排列。共用的金额格式保留两位小数和负号，分类占比以整月支出为分母，零支出时展示空态。

## 验收入口

单元测试位于 `app/src/test`。仪器测试位于 `app/src/androidTest`，覆盖 SQLite 迁移与持久化、表单结果回传、日期和类别组合筛选，以及新增、编辑、删除到月报刷新的完整流程。运行方式和答辩数据见 [README.md](README.md)。
