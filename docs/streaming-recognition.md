# 流式语音识别

[流式语音识别 1.0.2](https://github.com/KIGTTS/plugin-streaming-asr/releases/tag/v1.0.2) 固定使用内置的 SenseVoiceSmall INT8。安装后即可离线识别，讲话过程中分段刷新字幕，停顿或松手后确认整句。

## 使用

在「设置 → 语音识别 → 识别引擎」选择「流式语音识别」。先停止聆听，再点已选中的引擎即可进入设置。识别语言可选自动识别、普通话、粤语、英语、日语和韩语，与界面语言分开保存。

从 1.0.1 升级时，已选语言和线程数保留。原本使用轻量中文模型的继续识别普通话。原本使用自定义识别包的切换至自动识别，保留旧文件。插件不再提供识别包管理、导入或下载。

需要导入本地模型或从魔搭下载最新官方模型时，请安装单独的 [SenseVoice 语音识别](https://github.com/KIGTTS/plugin-sensevoice-asr)，它在断句后输出结果。

## 构建和验证

独立仓库的 `Prepare-MultilingualModel.ps1` 获取固定版本的模型和词表，并核对 SHA-256。离线构建可传入 `-SourceDirectory`，目录内需有 `model.int8.onnx` 和 `tokens.txt`。打包脚本会把模型、词表和许可放入签名插件，主程序不包含这些模型。详见[构建说明](https://github.com/KIGTTS/plugin-streaming-asr#构建)和[许可](https://github.com/KIGTTS/plugin-streaming-asr/blob/main/NOTICE.md)。

引擎在说话过程中使用多语言模型更新临时结果。识别服务将临时文本和确认文本分开，保留此前已确认的句子。入口、浮窗和连续输入见[识别服务说明](recognition-service.md)。

1.0.2 验证覆盖五种语言的指定与自动识别、旧配置迁移、签名包内容和连续升级。电脑 CPU 录音测试仅用于核对识别链路，手机延迟与嘈杂场景的准确率需在设备上另测。
