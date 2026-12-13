# Legado（阅读）

Legado 是一款 Android 阅读和听书应用，支持导入 TXT、EPUB 和小说书源，也可以给书中角色分配音色，合成有声书。

[下载最新版 APK](https://github.com/yoashau/Legado-Listen/releases/latest) · Android 6.0 及以上

书源解析、JavaScript 登录和章节缓存沿用阅读 Sigma 3.26.021623。Android 的 AI 设置使用手机本地保存的 OpenRouter 密钥。书源和 AI 请求从手机直接发出。

## 构建

准备 Git、Python 3、Node.js 22 或更新版本、JDK 17 和 Android SDK 36。在项目根目录运行以下命令。

```sh
npm ci --prefix synthesis
./build.sh --prepare
```

首次运行会下载固定版本的 Sigma。完成后，用 Android Studio 打开 `build/sigma/`。请在以下目录修改源码，然后重新运行 `./build.sh --prepare`。直接修改生成的工程可能会在下次构建时被覆盖。

| 目录 | 内容 |
| --- | --- |
| [src/](src/) | Kotlin 和 Jetpack Compose 界面、应用逻辑、资源与测试 |
| [synthesis/](synthesis/) | 有声书合成脚本与测试 |
| [pixiv/](pixiv/) | 内置小说书源、登录脚本与同步工具 |

### 构建签名 APK

发布签名文件默认放在 `~/.config/legado/android-signing/`，也可以通过 `LEGADO_SIGNING_DIR` 指定目录。目录里保存 `release.p12` 和 `password`，密钥别名为 `legado-reader`。后续版本使用同一套签名文件才能覆盖升级。

发布新版本时，在 `prepare.py` 中更新 `versionName` 并递增 `versionCode`。运行 `./build.sh` 生成 `dist/Legado-<versionName>.apk`。正式应用包名是 `io.legado.reader`。

## 试用

- 进入「发现 → 书源」，可以从网址、粘贴 JSON 或本地文件导入 Legado 小说规则。
- 全新安装的书架为空。导入 TXT、EPUB 或书架备份时，系统会打开文件选择器。
- APK 内置基于 [PixivSource](https://github.com/DowneyRem/PixivSource) 的小说书源，随应用升级。移除后可在书源管理中导入上述仓库地址恢复。登录后等 Pixiv 主页加载完成，点右上角的勾确认。

## 更新内置 Pixiv 书源

将 PixivSource 克隆到本地，运行 `python3 pixiv/sync.py --sync /path/to/PixivSource`，检查 `git diff -- pixiv/upstream.json` 后重新准备工程。同步脚本读取该仓库当前提交中的 `pixiv.json`。

## 许可

Android 代码按 GPL-3.0 提供，生成的 APK 包含 [Sigma 固定版本](https://github.com/Luoyacheng/legado-E/tree/4cfe9f7fd2f64507a80357c672c165cfee8d4c3c) 的许可文本。
