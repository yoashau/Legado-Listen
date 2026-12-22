# Legado Listen

Legado 是一款 Android 阅读和听书应用。你可以导入 TXT、EPUB，也可以在线找书。想把小说做成有声书时，可以只选感兴趣的章节，给旁白和每个角色分别挑选音色。

[下载最新版](https://github.com/yoashau/Legado-Listen/releases/latest) · 支持 Android 6.0 及以上版本

在发布页的 **Assets** 里下载以 `.apk` 结尾的文件。安装后，手机上显示的应用名是 **Legado**。

## 添加书籍

第一次打开时，书架是空的。点「书架」右上角的 **＋**，选择一种方式添加书籍。

- **导入书籍**　从手机里选择 TXT 或 EPUB 文件。
- **搜索书籍**　输入书名或作者，在搜索结果中点「添加」。
- **新建书稿**　自己填写书名和章节正文，也可以用一小段文字试试配音。

点封面开始阅读。阅读时可以调整字体和字号，也可以添加书签。

### 在线书源

应用内置了 Pixiv 小说书源。在「发现」里点 Pixiv 旁的「登录」，登录后等 Pixiv 首页加载完成，再点右上角的勾确认。

要添加其他书源，打开「我的 → 书源管理」，点右上角的 **＋**。可以输入书源链接、粘贴 JSON，或从手机中选择书源文件。

## 给书配音

只看书不需要配置模型。**识别角色和合成语音需要 OpenRouter API 密钥**，密钥保存在手机上。配音时，应用会把需要处理的正文发给 OpenRouter，所用模型可能收费。建议先试一章。

1. 打开「我的 → 模型设置」，填入 OpenRouter API 密钥。分别测试文本模型和语音模型，点「保存设置」。
2. 回到书架，长按封面，选「配音设置」。
3. 选好章节范围，点「识别角色」。在角色列表里逐个试听，想换音色就点「换声」。
4. 点「开始合成」。在「听书 → 合成队列」里可以查看进度。合成完成后，回到「听书」点「播放」。

阅读时点耳机图标，可以从当前章节开始听。还没配音的章节会打开「配音设置」。播放器支持调速、定时关闭和悬浮字幕。

**清理音频缓存会删除全部已合成的音频**，之后再听需要重新合成。

## 从源码构建

需要 Git、Python 3、Node.js 22 或更新版本、JDK 17、Android SDK Platform 36 和 Build-Tools 35.0.0。将 `ANDROID_HOME` 指向 SDK 目录。构建会调用 Sigma 自带的 Gradle Wrapper。

在仓库根目录运行以下命令。Windows 使用 PowerShell，Linux 和 macOS 上可以将 `python` 换成 `python3`，也可以继续使用 `./build.sh`。

```sh
npm ci --prefix synthesis
python build.py --prepare
```

首次运行会下载 [阅读 Sigma 3.26.021623](https://github.com/Luoyacheng/legado-E/tree/4cfe9f7fd2f64507a80357c672c165cfee8d4c3c)。完成后，用 Android Studio 打开 `build/sigma/`。

应用源码和测试在 [src/](src/)，语音合成脚本在 [synthesis/](synthesis/)，内置书源在 [pixiv/](pixiv/)。修改后重新运行 `python build.py --prepare`。直接改 `build/sigma/` 里的文件，下次构建时可能会被覆盖。

运行 `python build.py --test` 可重新准备工程并执行语音合成测试和 InkAura 单元测试。准备工程和测试都不需要签名文件。

在 Windows 上，如果项目和 Gradle 用户目录位于不同盘符，准备脚本会在生成的工程中关闭 KSP 增量处理，避免 Glide 生成代码时出现跨盘路径错误。其他项目的设置保持不变。

<details>
<summary>构建签名 APK</summary>

将签名文件 `release.p12` 和存放密码的 `password` 文件放在 `~/.config/legado/android-signing/`（Windows 默认在 `%USERPROFILE%\.config\legado\android-signing\`），或用 `LEGADO_SIGNING_DIR` 指定目录。密钥别名为 `legado-reader`。覆盖安装需要沿用同一套签名。

发布新版前，在 [prepare.py](prepare.py) 中更新 `versionName` 并递增 `versionCode`。运行 `python build.py`，安装包会生成在 `dist/Legado-<versionName>.apk`，包名为 `io.legado.reader`。

</details>

<details>
<summary>更新内置 Pixiv 书源</summary>

将 [PixivSource](https://github.com/DowneyRem/PixivSource) 克隆到本地，把下面的路径替换为该仓库的实际目录。

```sh
python pixiv/sync.py --sync /path/to/PixivSource
git diff -- pixiv/upstream.json
```

脚本读取该仓库当前提交中的 `pixiv.json`。确认变更后，重新运行 `python build.py --prepare`。

</details>

## 许可

Android 代码按 GPL-3.0 提供。安装包中包含 Sigma 的许可文本。
