// 根构建文件统一声明各模块使用的插件版本，具体 Android 配置位于 app 模块。
plugins {
    alias(libs.plugins.android.application) apply false
}
