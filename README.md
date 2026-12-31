# 个人记账本

基于 Java、XML 和 Android SQLite 的个人记账本，采用「流水优先」首页，支持收支记录的新增、编辑、删除、组合筛选和月度统计。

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

Debug APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。

`ItemLedgerEntryBinding`、`ActivityEntryFormBinding`、`ActivityMonthlyReportBinding`、`HeaderLedgerBinding`、`SummaryLedgerBinding` 和 `FiltersLedgerBinding` 由 Gradle 根据 `app/src/main/res/layout/` 中对应的 XML 生成。Android Studio 标红时，先同步 Gradle，再运行 `./gradlew.bat assembleDebug`。Debug 生成源码位于 `app/build/generated/data_binding_base_class_source_out/debug/out/com/example/homework/databinding/`。

## 当前项目结构

```text
app/src/main/java/com/example/homework/
├── data/local/       SQLite 表结构、数据库初始化和流水仓库
├── domain/ledger/    查询条件与仓库接口
├── model/            流水、类别、收支类型、月度汇总与支出构成
├── ui/ledger/        首页筛选、整月摘要和 RecyclerView 流水列表
├── ui/entry/         新增、编辑和删除流水
└── ui/report/        月度收支与支出构成

app/src/main/res/layout/
├── activity_main.xml
├── bottom_navigation.xml
├── activity_entry_form.xml
├── activity_monthly_report.xml
├── fragment_ledger.xml
├── header_ledger.xml
├── summary_ledger.xml
├── filters_ledger.xml
├── item_ledger_entry.xml
└── item_expense_category.xml
```

更多边界说明见 [ARCHITECTURE.md](ARCHITECTURE.md)。

## 当前进度

- 已选择流水优先首页，建立首页 Fragment、RecyclerView 适配器和空状态布局。
- 首页月份导航、收支摘要、日期和类别筛选、查询状态与流水共用 RecyclerView 的纵向滚动区域。页头按区域分项渲染，小屏或放大字体时仍可逐段查看所有入口和流水。
- 首页和月报使用共用底部导航。流水按日期分组，月报和流水使用一致的青绿色视觉样式，记账页提供收支切换、类别下拉选择和日期选择。
- 建立金额以整数分存储的流水模型、类别模型和月度汇总模型。
- 建立 SQLite `ledger_entries` 表结构、日期索引及仓库接口。
- 已完成 SQLite Schema 阶段：固定流水表约束、日期索引和数据保留型升级入口，并添加数据库仪器测试。
- 已完成 SQLite 仓库阶段：新增 SqliteLedgerRepository，支持流水列表、详情、月度汇总及按 ID 增改删，并添加仓库仪器测试。
- 已完成当月列表阶段：LedgerFragment 使用后台线程按月份和类别查询流水，RecyclerView 通过稳定 ID 与 DiffUtil 更新，支持月份切换、类别筛选、空态和查询错误提示。
- 已完成新增表单阶段：支持收支类型、金额转分、按类型切换类别下拉选项、日期选择、备注校验、SQLite 新增和 Activity Result 回传记录 ID；首页在返回后刷新并定位到新记录月份。
- 点击流水可按 ID 编辑原记录或确认删除。返回首页时保留月份、日期和类别，刷新流水列表和所选整月的收支摘要。
- 首页可组合日期与类别筛选。选中跨月日期会切换月份，使用月份箭头会清除具体日期并保留类别。「清除日期」和类别「全部」可分别重置条件。选中具体日期时，「记一笔」会预填该日。
- 从首页摘要点「月报」查看所选整月的收入、支出、结余和分类占比。月报可单独切换月份，返回首页后继续使用原有筛选。月报每次打开都从 SQLite 读取最新数据。
- 首页、月报和编辑详情查询失败时可重新加载。表单保存失败时保留输入，可再次保存。系统重建页面时恢复浏览条件和未提交的表单内容。
- SQLite 数据库版本 2 为类别与日期组合筛选增加复合索引。已安装版本升级时保留原有流水及 ID。
- 启用 View Binding 并添加 RecyclerView 依赖。

## 测试与答辩演示

在项目根目录运行单元测试。连接一台 API 24 或以上版本的模拟器或设备后，可通过 Gradle 运行仪器测试。

```powershell
./gradlew.bat test
./gradlew.bat connectedDebugAndroidTest
```

也可在 Android Studio 的终端中直接使用 AndroidJUnitRunner 运行仪器测试。

```powershell
./gradlew.bat assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.example.homework.test/androidx.test.runner.AndroidJUnitRunner
```

阶段 10 已在 API 36 模拟器完成记账端到端验收，并检查 320 × 480 dp、200% 系统字体和夜间主题组合。AndroidJUnitRunner 在专用模拟器上直接运行的 23 项仪器测试全部通过。

答辩时，在同一个月录入 ¥2300.00 收入、¥18.50 餐饮支出和合计 ¥84.50 的其他支出。用日期和餐饮筛选找到午餐，点击流水修改备注。先取消删除，再确认删除午餐。首页与月报的支出由 ¥103.00 变为 ¥84.50，结余由 ¥2197.00 变为 ¥2215.50。重新打开应用并选回该月，确认剩余流水仍可查询。
