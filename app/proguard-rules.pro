# 在此添加项目专用的 ProGuard 规则。
# 通过 app/build.gradle.kts 中的 proguardFiles 配置指定要应用的规则文件。
#
# 详细说明请参阅 Android 官方 R8/ProGuard 文档。

# 如果项目通过 WebView 使用 JavaScript，请取消以下规则注释，
# 并将类名替换为 JavaScript 接口类的完整限定名：
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# 取消以下规则注释可在调试堆栈中保留行号信息。
#-keepattributes SourceFile,LineNumberTable

# 保留行号信息时，可取消以下规则注释以隐藏原始源文件名。
#-renamesourcefileattribute SourceFile
