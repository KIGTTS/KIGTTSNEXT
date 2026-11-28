# 1.0.0 发布准备

收到明确的正式上线指令前，KIGTTS、官方插件、资源包和模板的版本固定为 `1.0.0`，构建号固定为 `10000`，插件 API 固定为 `1`。Android 安装包公开预发布并沿用固定下载地址。

后续变更继续向下兼容。更新接口和数据格式时，验证旧插件、资源包、备份和已有安装数据仍能正常加载，并为需要转换的数据保留迁移路径。

## Android 安装

正式包沿用 `com.lhtstudio.kigtts.app`。发布签名脚本会核对旧版证书指纹并验证签名后的 APK。官方插件的签名清单署名为 KIGTTS，继续使用原有的发布者密钥。

```powershell
./tools/Build-OfficialRelease.ps1 -SigningBackup <本地正式签名备份>
```

主程序统一使用 `com.lhtstudio.kigtts.app`。原先装在 `com.kigtts.next` 里的测试数据可以先导出备份，再导入正式包。

## 公开预发布与覆盖更新

- [GitHub APK](https://github.com/KIGTTS/KIGTTSNEXT/releases/download/v1.0.0/KIGTTS-1.0.0.apk) 使用 `v1.0.0` 预发布的同名附件。
- [魔搭 APK](https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Official-Plugins/resolve/master/android/KIGTTS-1.0.0.apk?view=false) 使用 `LHTSTUDIO/KIGTTS-Official-Plugins` 的 `master` 分支和 `android/KIGTTS-1.0.0.apk` 路径。用 Git LFS 提交该路径的替换文件。

核对本地 APK 的包名、版本和签名后，上传同一份文件。GitHub 在现有 Release 替换附件。

```powershell
gh release upload v1.0.0 app/build/outputs/apk/official/KIGTTS-1.0.0.apk --clobber --repo KIGTTS/KIGTTSNEXT
```

每次替换都更新 Release 的构建说明和对应源码提交，并从两个公开链接匿名下载，核对大小及 SHA-256。正式上线指令到达后，沿用 `v1.0.0` 转为正式发布，同步魔搭 `android/latest.json` 和市场目录。预发布期间 `android/latest.json` 的 `release` 保持为 `null`。

## 升级和资源

- 同包名旧版本的首次升级会读取原数据，再显示升级欢迎页。权限和预设快捷文本页从升级流程略过。
- 来自旧版的音效和快捷文本进入快捷文本库，名片进入扩列收藏夹。悬浮窗第三方入口按原组件名称迁移。
- Piper 语音包可以在安装引擎前保留。缺少引擎时会提示打开对应下载入口。旧 Kokoro 文件留在源数据中。
- 已签名的预览 API 9–38 插件和预览 API 29–38 资源仍可加载。新资源按 API 1 打包。

## 拓展市场

发行清单只列独立分发的插件。AI 助手、插件编辑器、原生构建、拓展市场、朗读、识别和手势已由主程序提供。拓展市场源码作为主仓库的 `market` 模块维护，旧插件仓库保留历史发布。详见[仓库结构](repositories.md)。

市场目录引用的每个包都需要真实的版本、大小、签名者指纹和 SHA-256。资源包可以独立重建，历史发布目录与兼容包保留其原始文件。

正式发布时同时上传 SDK 1 的 Java 与 Kotlin 二合一工具链，并更新编辑器的下载地址与校验值。
