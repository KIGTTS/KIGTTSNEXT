# 增量流式识别插件

`engine.streaming-asr` 是独立的 Android DEX/JNI 插件，源码采用 MIT 许可。1.0.1 内置 Zipformer 14M INT8 和 SenseVoiceSmall INT8，安装后即可离线使用。两个模型都随插件分发，主程序无需更新。

## 使用

在拓展市场安装或更新「流式语音识别」。进入设置中的「语音识别」，选择该引擎。需要切换时，先停止聆听，再打开「流式识别包 → 识别语言」。

- 可选自动识别、普通话、粤语、英语、日语或韩语。默认使用轻量普通话模型。自动识别和其他四种语言使用内置多语言模型。
- 识别语言单独保存，不随界面语言改变。升级会保留原先选中的自定义识别包。选择内置语言会切回对应的内置模型，已导入的识别包仍可再次选用。
- 下载识别包：可选目录另提供英文轻量、中英双语，下载按预先核验的 SHA-256 校验。可从自定义 HTTPS 地址下载其它在线包，需提供可信 SHA-256。
- 导入识别包：支持 `.kigasr`、ZIP、官方 tar.bz2 和 tar.gz。可同时保留多个语言包，选用当前识别包，按语言筛选、置顶与拖动排序。
- 条目详情支持名称、备注和语言说明修改、更新、导出与二次确认删除。修改或切换模型前需停止识别；文件更新先验证新包，再交换目录，保留包 ID、选择、名称、备注、置顶与顺序。
- 单语言包识别对应语言；双语模型可在同一选用包中识别中文和英文。语言标签仅用于管理与筛选，不能为模型增加不支持的语言。`RecognitionConfig.language` 不会强行修改选用模型的词表。

可选下载、自行导入模型、暂存、配置及导出都在 `appdata/Kigtts/plugin/plugindata/engine.streaming-asr/`。内置模型从签名插件的只读资产目录直接加载。包内提供 Zipformer 的 Apache-2.0 许可和 SenseVoiceSmall 的 FunASR 模型许可，详见[插件说明](https://github.com/KIGTTS/plugin-streaming-asr/blob/main/NOTICE.md)。

## 支持的模型与包格式

支持在线 Transducer（Zipformer/Zipformer2/Conformer/LSTM）、在线 Paraformer、Zipformer CTC 与 NeMo CTC。官方在线包会识别 streaming 目录、tokens.txt 与模型文件，优先采用 int8；其它布局需要显式清单。不得把 SenseVoice、Whisper 等离线模型当成在线模型导入。

新增语言通过导入相应在线识别包扩展，不要求主程序更新。官方 Transducer 模型列表见 [sherpa-onnx 在线模型说明](https://k2-fsa.github.io/sherpa/onnx/pretrained_models/online-transducer/index.html)，固定版本适配接口见 [OnlineRecognizer](https://github.com/k2-fsa/sherpa-onnx/blob/v1.12.38/sherpa-onnx/kotlin-api/OnlineRecognizer.kt)。其它语言是否可识别取决于模型与固定运行库的兼容性；首轮实解码仅覆盖中文、英文和中英双语 Transducer。

`.kigasr` 是 ZIP，根目录包含 UTF-8 `asr-pack.json` 与模型资源。也可导入含一个嵌套清单的 ZIP；安装时规范化为一个根清单。示例：

```json
{
  "format": 1,
  "name": "中英双语识别",
  "languages": ["zh", "en"],
  "architecture": "TRANSDUCER",
  "files": {
    "encoder": "encoder.int8.onnx",
    "decoder": "decoder.onnx",
    "joiner": "joiner.int8.onnx",
    "tokens": "tokens.txt"
  },
  "modelType": "",
  "sampleRate": 16000,
  "remark": "",
  "pinned": false,
  "order": 0
}
```

`architecture` 可为 `TRANSDUCER`、`PARAFORMER`、`ZIPFORMER_CTC`、`NEMO_CTC`。Paraformer 使用 encoder/decoder/tokens；两种 CTC 使用 model/tokens。`modelType` 留空时按 ONNX 模型自身元数据识别。仅支持 CPU；线程 1–4，默认 2。单声道 PCM16，采样率取包声明，默认 16 kHz。

压缩包限制解压总大小 2 GiB、最多 10,000 条目，拒绝越界、重复路径、tar 链接与特殊文件。不完整模型不会替换既有包。导出是完整模型包，临时文件在本插件 tmp，用户保存或取消后由宿主清理。

## 流式行为与验证

多语言模式使用 sherpa-onnx 1.12.38 的 SenseVoice 离线解码器，按所选语言或自动模式解码。说话期间定期重算当前短句，并根据推理耗时降低刷新频率。停顿约 600 毫秒、语音窗口达到 12 秒或输入结束时确认结果。完整录音只解码一次。下次开始聆听时，常驻引擎会根据模型、语言和线程配置决定是否重建。

### 普通话轻量模型和导入的在线模型

每次录音持续使用同一个在线模型/解码器，以不超过 100 ms 的 PCM 切片转换样本并解码已就绪块，不保存无限录音历史。模型当前假设形成变化的 Partial（允许空值清除旧假设）；端点输出非空 Final，reset 当前句后继续。显式端点为 2.4 秒空白、1.4 秒句尾静默、20 秒长句；后端不报告端点时，累计 30 秒也固化/reset。规则依据固定 [官方 EndpointConfig](https://github.com/k2-fsa/sherpa-onnx/blob/v1.12.38/sherpa-onnx/kotlin-api/OnlineRecognizer.kt)，按停顿与长度分句，不保证语义标点。正常 EOF 补右上下文并 inputFinished，只冲刷尚有输入的尾句，刚 reset 不重复灌静默。Paraformer 补 0.8 秒，其它补 0.3 秒。取消/错误释放会话，不把临时假设强制固化。完整录音也使用同一后端但不启用端点，返回一次完整结果；它不等于在线 UI。

本地专项覆盖中间事件早于 EOF、端点重置、不重复尾句、2,000 端点复用同一解码器、无端点长音频兜底、大块输入有界转换、取消后再次识别、空输入/静音、格式错误、模型并存/选择/排序/置顶、更新回滚、导出回导、路径拒绝及下载校验/范围。主 APK 扫描确认没有引擎实现、模型或 `.kigplugin` 资产。

Windows CPU 使用同版本 sherpa-onnx 实际解码官方固定录音：中文轻量与英文轻量分别产生 24 / 30 次 EOF 前中间结果，并各输出两句最终文本；同一中英双语包也在中文与英文录音上产生中间和最终结果。小双语模型的中文录音有明显漏词，英文也有错词；功能链路通过不代表精度验收。首次出现中间结果的音频位置约 0.8–2.4 秒，不是 Android 延迟测量。

可复现实解码：先将三个官方目录包下载到对应 Windows 插件 Appdata/downloads，再用安装 `sherpa-onnx==1.12.38` / NumPy 的 Python 3.12 运行 `tools/Verify-StreamingModels.py --data-dir <对应插件 Appdata>`。解析、测试音频、规范包与 JSON 报告仍在该插件目录。

`StreamingRecognitionDeviceTest` 通过主程序和内置识别服务调用独立引擎，验证 Android DEX/JNI、中英文包共存、EOF 前实时结果、取消后重用与完整录音。zhPack/zhWav/enPack/enWav 都必须位于手机 engine.streaming-asr 数据目录，测试保留流式插件与导入包。

引擎输出 Partial/Final，服务统一转换为有界 `Transcript(committed, partial, sequence, finalized)`，临时修订不覆盖已固化前文，重复句保留独立序号。界面、浮窗及连续输入归识别服务，详见 [服务说明](recognition-service.md)。手机安装、跨进程、实际麦克风和长时间连续字幕的当次结果集中记录在 [Release 验证记录](release-testing.md)，此前 Windows 后端结果不能代替 Android 延迟/精度验收。
