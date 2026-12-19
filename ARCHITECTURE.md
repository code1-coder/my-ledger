# 项目骨架

项目以 Java、XML 和本地 SQLite 为基础，先使用 Android Framework 和现有依赖。页面层只负责展示和转发交互，数据层通过仓库接口访问。首个可交付方向为流水优先。

## 分层结构

`com.example.homework`

- `ui` 放页面、列表适配器与交互。`MainActivity` 承载 `LedgerFragment`，`EntryFormActivity` 作为新增和编辑入口，`MonthlyReportActivity` 承载月报。LedgerFragment 在后台线程查询当月流水并在主线程更新视图，Adapter 仅绑定记录和回调稳定 ID。
- `domain.ledger` 定义查询条件和 `LedgerRepository` 接口。界面可依赖接口，不需要知道 SQLite 游标和 SQL。
- `data.local` 保存数据库、表名常量和 SqliteLedgerRepository。仓库负责明确列投影、selectionArgs、Cursor 关闭、模型映射及增改删和月度聚合。
- `model` 保存流水、类别、收支类型和月度汇总模型。金额统一使用分。

## 包与界面文件

| 路径 | 用途 |
|---|---|
| `ui/ledger` | 首页、流水列表和 RecyclerView 适配器 |
| `ui/entry` | 新增与编辑记录 |
| `ui/report` | 月度统计 |
| `domain/ledger` | 查询筛选与存储接口 |
| `data/local` | SQLite 表定义和数据库版本 |
| `model` | 跨页面和数据层共用的类型 |
| `res/layout/fragment_ledger.xml` | 结余、筛选、流水列表和空状态 |
| `res/layout/item_ledger_entry.xml` | 单条流水外观 |
| `res/values/strings.xml` | 首页标题、摘要、筛选和空状态文案 |
| `res/values/styles.xml` | 首页类别筛选 Chip 的最小触控尺寸 |
| `res/layout/activity_entry_form.xml` | 新增及编辑共用表单，编辑时提供删除入口 |
| `res/layout/activity_monthly_report.xml` | 月报页面入口 |

## 数据约定

SQLite 表为 `ledger_entries`。主键 `_id` 使用 INTEGER，自增。类型取 `income` 或 `expense`。金额存为正整数分，收入和支出由类型区分。类别与类型对应。日期按 `YYYY-MM-DD` 存储，备注可空。按日期建立索引。

新增与编辑共用 `EntryFormActivity`。显式 Intent 在新增时传入可选日期，在编辑时只传流水 ID。`EntryFormViewModel` 在后台通过 `LedgerRepository` 回查、保存或删除流水，并在配置变更时保留任务结果。表单区分操作成功与记录已不存在，并通过 Activity Result 回传操作类型及流水 ID。

编辑、删除或记录失效后，`LedgerFragment` 保留当前月份、日期和类别，重查列表并用 DiffUtil 更新。查询失败时显示错误提示和不可用金额。

`LedgerFilter` 包含必需的月份和可选的日期、类别。仓库用月初（含）到下月月初（不含）限定范围，再以 AND 追加日期和类别等值条件。条件值通过 `selectionArgs` 绑定。首页独立调用 `getMonthlySummary(month)` 查询所选整月的收入、支出与结余。

`LedgerFragment` 保存月份、日期和类别 ID，重建时恢复选项。月份箭头清除日期并保留类别，选中异月日期会同步月份。类别 Chip 的 tag 使用 SQLite 存储的稳定类别 ID，从「记一笔」进入时通过 `EXTRA_ENTRY_DATE` 预填已选日期。

## 建议后续实施顺序

1. 实现月报页面和支出分类统计。
2. 补足生命周期与迁移验收，完成端到端设备验证。
