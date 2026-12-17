# SPW Lyrics — 音乐标签编辑器（Windows 独立版）

SPW Lyrics 原本是 [SPW](https://github.com/Moriafly/SPW) 的歌词插件。本分支
`feat/standalone-app` 将它改造为一个不依赖 SPW 的 Windows 桌面应用，只保留音乐标签、
封面、内嵌歌词的编辑与在线搜索/批量处理能力，不包含音乐播放和打轴功能。

应用基于 Kotlin + Compose Multiplatform Desktop 构建，界面使用
[Salt UI](https://github.com/Moriafly/SaltUI)；歌词、标签、封面与在线来源等核心逻辑
沿用原项目，仅移除了插件宿主集成、播放联动与自动打轴模块。

## 功能

- **曲库管理**：导入文件夹或打开单个音频文件，扫描 MP3 / FLAC / M4A / OGG / WAV 等格式，
  支持搜索歌曲、歌手或文件名。
- **标签编辑**：歌曲名、歌手、专辑等字段，封面选图/移除/恢复，内嵌歌词编辑与格式选择
  （TTML / LRC / 增强 LRC 等），修改先记入草稿，确认后写回音频文件。
- **在线歌词搜索**：多来源搜索、歌词预览、元数据查看、时间调整、应用歌词，也支持从本地
  歌词文件导入。
- **元数据与封面**：在线匹配歌曲信息与封面并导入。
- **批量处理**：缓存歌词、批量写入所选音频的歌词/标签/封面、重试失败项、刷新音乐库。
- **界面**：默认浅色主题（可切换深色），Salt UI 组件，内置 MiSans 界面字体，设置与教程重置。

> 本应用不提供音频播放、逐字/逐行打轴和自动对齐功能，也不再作为 SPW 插件运行。

## 运行

成品是单个可执行文件 `dist/SPW-Lyrics.exe`：

1. 双击运行。首次启动会把内嵌的运行时解压到
   `%LOCALAPPDATA%\Programs\SPW Lyrics`（约 137 MB，显示进度窗口），之后启动直接进入应用。
2. 无需安装 JRE，也无需管理员权限。
3. 解压位置随当前 Windows 用户变化；升级新版本 exe 后会自动替换旧运行组件。

当前 exe 未做代码签名，Windows SmartScreen 可能提示“未知发布者”，选择“仍要运行”即可。

### 数据位置

- 应用设置、界面状态、歌词缓存、AMLL 索引、LrcShare 目录、歌词延迟等：
  `%LOCALAPPDATA%\SPW Lyrics`
- 应用运行组件：`%LOCALAPPDATA%\Programs\SPW Lyrics`

要完整卸载，删除以上两个目录即可；编辑过的音频标签会写回原音频文件，不受影响。

## 从源码运行

环境要求：

- Windows 10/11 x64
- JDK 25（`JAVA_HOME` 指向 JDK 安装目录）
- 项目自带 Gradle Wrapper（Gradle 9.8.0），首次运行会联网下载 Gradle 与 Maven 依赖

```powershell
.\gradlew.bat run
```

首次需要下载 Compose、Salt UI、jaudiotagger、OpenCC 等依赖。项目使用 Kotlin JVM
toolchain 25，请确保 JDK 25 可用。

## 构建单文件 exe

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-25"
powershell -ExecutionPolicy Bypass -File packaging\windows\build-portable.ps1
```

脚本会执行以下步骤：

1. 调用 Gradle `createDistributable`，生成 jpackage 应用镜像
   `build\compose\binaries\main\app\SPW Lyrics`；
2. 将应用镜像压缩为 `build\portable\payload.zip`；
3. 编译 `packaging\windows\Launcher.cs`，把 `payload.zip` 作为嵌入资源打包进
   `dist\SPW-Lyrics.exe`（.NET Framework 4.x 自解压启动器）；
4. 首次运行时启动器将内嵌 zip 解压到 `%LOCALAPPDATA%\Programs\SPW Lyrics`，校验收据后
   直接启动 `SPW Lyrics.exe`。

说明：

- 启动器使用 Windows 自带的 .NET Framework 4.x（Windows 10/11 默认包含）；如系统未启用，
  需要先启用 .NET Framework 4.8。
- 构建脚本会通过 `WIX_PATH` 指向一个空目录，避免 Compose 插件为 `createDistributable`
  去下载 WiX；只有生成 MSI/EXE 安装器时才需要 WiX。
- 图标由 `packaging\windows\make-ico.ps1` 生成，已提交为 `app.ico`，一般无需重新生成。
- 如需使用 PowerShell 5.1 执行脚本，脚本文件应为 UTF-8 with BOM 编码（仓库中的 `.ps1`
  已按此保存）。

## 项目结构

```
src/main/kotlin/dev/spwlyrics/
├── desktop/                 # 独立应用入口与宿主适配
│   ├── Main.kt
│   ├── host/                # AppRuntime、AppPaths 等进程级运行时
│   └── ui/                  # Compose 桌面界面（主界面、设置、主题）
├── codec/ storage/          # 音频标签、歌词编解码、封面读写
├── provider/                # 在线歌词/元数据来源
├── application/             # 标签编辑、歌词搜索、批量处理等业务逻辑
└── domain/                  # 领域模型
packaging/windows/           # 单文件 exe 启动器、清单与打包脚本
```

原插件宿主代码（`integration/`、`plugin.json`、SPM 扩展、外部播放 API 等）已移除；
与播放/打轴相关的领域代码也已从本分支删除。

## 许可

[MIT 许可证](LICENSE) · [第三方声明](THIRD_PARTY_NOTICES.md)

核心代码来自
[GaBoron/SPW-Lyrics](https://github.com/GaBoron/SPW-Lyrics)，SPW 与 Salt UI 的相关权利
归其原作者所有。界面字体 MiSans 由 Xiaomi 提供，遵循
[MiSans 字体知识产权许可协议](https://hyperos.mi.com/font/zh/download/)。
