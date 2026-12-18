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
| `res/layout/activity_entry_form.xml` | 表单页面入口 |
| `res/layout/activity_monthly_report.xml` | 月报页面入口 |

## 数据约定

SQLite 表为 `ledger_entries`。主键 `_id` 使用 INTEGER，自增。类型取 `income` 或 `expense`。金额存为正整数分，收入和支出由类型区分。类别与类型对应。日期按 `YYYY-MM-DD` 存储，备注可空。按日期建立索引。

页面采用 Android View Binding，通过生成的 Binding 类获取视图。流水首页已完成静态信息层级、当月流水查询、月份切换、类别筛选、稳定 ID 的 DiffUtil 列表更新、独立滚动区域和空状态入口。数据库已固定 `ledger_entries` 表的 type/amount CHECK 约束和 entry_date 索引，并提供不会删除既有数据的版本升级入口。SqliteLedgerRepository 已完成流水查询、详情查询、按 ID 增改删和按月收入/支出聚合，金额始终以整数分映射。表单与月报 Activity 仍处于后续阶段。

## 建议后续实施顺序

1. 用 Intent extras 传递日期或流水 ID，接通表单页面返回结果。
2. 实现仓库和 SQLite 查询，将当月流水按日期加载至首页 RecyclerView。
3. 实现新增、更新和删除，在成功返回后重查列表并更新摘要。
4. 接入日期和类别筛选，再加入月度收入、支出和结余汇总。
5. 补足输入校验、删除确认、空状态和数据库升级迁移。

目前这些页面和类只建立清晰的后续接口。CRUD、Intent 参数、筛选逻辑、汇总查询及迁移升级尚未实现。
