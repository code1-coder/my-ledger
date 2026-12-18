# homework

这是一个基于 Java 和 XML 布局的 Android 项目。应用模块位于 `app/`，最低支持 Android 7.0（API 24）。

## 本地开发

使用 Android Studio 打开项目根目录，选择 JDK 17 作为 Gradle JDK，并通过 SDK Manager 安装 Android SDK Platform 34。Gradle 同步后，在模拟器或真机上运行 `app`。

也可以在已配置 JDK 和 Android SDK 的终端中构建 Debug APK。

- Windows PowerShell：`./gradlew.bat assembleDebug`
- macOS 或 Linux：`./gradlew assembleDebug`
