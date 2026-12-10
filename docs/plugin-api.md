# KIGTTS 1.0 插件 API 1

正式插件从 API 1 起算，包含此前预览阶段已提供的接口。宿主仍可读取已验签的预览 API 9–38 插件和预览 API 29–38 资源包。以下的预览版本小节保留各项能力的来历。

当前 SDK 为 API38，宿主接受 API9–38 签名包。AI助手0.9.25的通用文件附件需要API31，插件商店0.16.0需要API30。API8及更早的DEX包需由同一发布者重新构建并递增versionCode。专用包、签名、资源归属及安装规则见 [插件包](plugin-packages.md)；文件会话见 [API31说明](api31-chat-files.md)。

插件实现 `KigPlugin`，提供 `PluginDescriptor`、可选语音引擎/资源管理器、`PluginContributions` 和页面。外置原生代码在独立工作进程运行，宿主通过规范代理传输数据并渲染 UI；插件不持有宿主 Activity、View 或 Compose 实例。`attach` 提供专属资源环境，`close` 在会话取消并结束后释放资源。

## API38 首页栏位闲置淡化

`HomeChromePresentation(fadeHeaderWhenIdle = true, fadeDockWhenIdle = true)` 分别控制主界面的顶栏和快捷文本底栏（含横屏侧栏），两项默认关闭。栏位闲置后降低不透明度，触摸或键盘操作立即唤醒，保留栏位布局和首击响应。开启顶栏淡化时，系统状态栏也会在闲置后隐藏，唤醒时恢复，首页仍保留同一安全区。宿主遵循系统无障碍超时及减弱动态设置，在编辑、语音输入和快捷文本面板展开时保持全亮。

- 字幕渲染器可通过 `PanelPresentation(homeChrome = ...)` 让淡化随渲染器启停。
- 其它插件可返回 `PluginOutcome.SetHomeChrome(presentation)`，在当前宿主会话中单独控制首页栏位。传 `null` 清除本插件的请求，停用插件也会清除。多个插件分别请求时，每个栏位只需有一个有效请求就会启用淡化。

## API37 原生字幕与外观

`PluginOutcome.SetNativeSubtitleRenderer` 接收 `NativeSubtitleRenderer.Led` 数据和可选的 `PanelPresentation`。宿主用原生 Canvas 绘制并保留原文、编辑、缩放、全屏和快捷文本手势。`renderer = null` 关闭调用插件的显示；`collapseQuickText` 仅在首次选中当前渲染器时收起面板，修改样式时可在同一结果中附带新的 `controls`。渲染器的 `appearance` 只作用于显示期间的首页，切到其它页面会恢复对应页面的设置。

- **临时覆盖** `PluginOutcome.SetTemporaryAppearance(AppearancePatch(...))` 在触发动作的页面生效，不重建页面或写入永久配置。返回或离开时恢复，再进入页面需重新请求。传 `null` 可清除本插件的覆盖。
- **常驻修改** `PluginOutcome.ChangeSavedAppearance(AppearancePatch(...))` 由宿主弹窗询问用户。同意后只修改请求中列出的字段，并保存到软件外观设置。
- `AppearancePatch` 各字段可独立省略。可设置 ARGB 主题色、跟随系统／亮色／暗色、背景图、0 到 1 的遮罩深度、纯黑深色模式和三档对比度。背景使用调用插件的 `PluginResource`，通过宿主图片导入器验证；`AppearanceBackground.Clear` 移除背景。只切暗色时沿用用户取色设置。

API36 及更早的 HTML 字幕渲染结果继续可用。

## 能力与宿主操作

能力在包清单 `capabilities` 中声明；环境接口绑定调用插件，JSON 不能伪造资源所有者。`app-control` 提供 `PluginEnvironment.appBroker`；`quick-text-read`/`quick-text-write` 提供 [快捷文本 broker](quick-text-plugin-api.md)。`speech-service`、`asr-service` 分别提供合成和识别代理，`network` 控制正式下载/网络资源入口。能力校验约束宿主接口，原生代码仍使用应用 UID。

`stickers-read`/`stickers-write` 提供 `PluginEnvironment.stickerBroker`，用于拍立得名片、文字/图片图层和自定义贴纸库。支持分页读取、调用方目录图片副本、名片 PNG、批量事务与原生删除审核。`ImportMedia` 和 `PublishQuickMedia` 与快捷文本图片双向转换，另要求对应快捷文本读/写能力，见 [名片与贴纸](stickers-api.md)。

`AppBroker.request(AppCommand)` 支持能力发现、当前状态、原生导航、字幕、自动朗读、朗读/停止、已开放设置、跨插件动作和资源投递。调用前读取 `Describe`，按实际支持的目标与设置键构造请求，不能把任意设置当成已开放能力。

- `PluginAction(pluginId, actionId, inputs)` 只可调用目标贡献中明确列出的 `automationActions`。确认、删除、安装批准等私有按钮不因显示在页面中而成为自动化接口。
- `DeliverResource(pluginId, source, actionId)` 将调用方自身的资源复制到目标 inbox，并调用明确开放的接收入口。编辑器/构建器仍负责检查与审核；返回 accepted/pending 不表示安装或构建完成。
- `managedPackages` 仅报告源码运行时已经批准的项目版本，草稿不计入已安装依赖。
- `sourceAction` 必须同时属于 `automationActions`。源深链接只传入未受信任的 `inputs["url"]`；宿主不自动请求网络或信任源。

`PluginContext.locale` 与 `PluginEnvironment.locale` 提供当前语言标签。`PluginLocalization` 描述插件的默认/支持语言，`PluginStrings` 可读取自身 `assets/i18n/*.json` 并回退默认语言。它们是 UI 本地化接口，不改变语音模型支持的语言，也不代表所有内置文案已经翻译。

## UI 扩展位置

| UiSlot | 位置 |
| --- | --- |
| HEADER_START / HEADER_END | 横版 Logo 两侧 |
| EDITOR_TOP_START / EDITOR_TOP_END | 大字幕左上 / 右上 |
| EDITOR_BOTTOM_START / EDITOR_BOTTOM_END | 大字幕左下 / 右下 |
| EDITOR_MENU | 大字幕菜单条目 |
| LISTENING_BOTTOM_START / LISTENING_BOTTOM_END | 聆听面板底部两侧 |
| QUICK_PANEL_START / QUICK_PANEL_END | 快捷面板横条两侧 |
| TAB_START / TAB_END | 分组滚动栏首尾 |

`UiPresentation.BUTTON` 用于按钮；只有 EDITOR_MENU 使用 MENU_ITEM。`UiButtonStyle.ICON`/ICON_TEXT 分别提供图标或图标文字。宿主统一控制配色、尺寸、圆角、按压形变、触感和过渡；空间不足时压缩为图标，超量入口收进更多菜单。右侧动作从右向左排列。大字幕底部中央留给宿主光标移动条，插件不能占用。

动作 ID 在同一插件内唯一，按 pluginId/actionId 路由，并以 order 和命名空间稳定排序。实时添加、撤销和同 ID 内容修改有过渡；退场快照立即禁止操作，已撤销动作不会执行。贡献变化不重建正在拖动的快捷入口。聆听面板缩为单行时临时隐藏底部按钮，不改变插件贡献。

`PluginContributions.gestures` 可提供 `QUICK_TEXT_LONG_PRESS`。没有贡献时长按无行为，点击/上滑仍展开面板。动作和手势共用唯一 ID；冲突按注册顺序选择贡献者。当前识别服务拥有聆听和语音输入入口，不需要另装入口插件。

## 设置入口

主页设置键直接打开设置，当前 UI 不使用抽屉。插件通过 `SettingsEntry(id, label, pageId, icon, cardId, cardTitle, summary, order)` 将页面并入原生设置卡片：

```kotlin
SettingsEntry("recognition", "语音识别", "manager", PluginIcon.MIC,
    cardId = "audio", cardTitle = "音频", summary = "聆听字幕与语音输入")
```

保留卡片 ID 为 `appearance`、`audio`、`content`、`extensions`，标题和卡片顺序由宿主管理。其它 cardId 可建立自定义分组，使用 cardTitle；条目按 order 排列。`PluginIcon.NONE` 省略条目图标，不保留空白图标位。旧 `drawerEntries` 作为兼容设置入口并入功能与扩展，同 pageId 已有正式 SettingsEntry 时去重；其名字不再表示存在抽屉。

依赖缺失时不注册功能按钮/手势，低频设置仍可访问。详细样式见 [页面规范](plugin-page-style.md)。

## 页面协议与过渡

`page(pageId, context)` 返回 `PluginPage`。声明块包括：

| PageBlock | 宿主组件 |
| --- | --- |
| Text / Notice | 说明、标题与主题提示 |
| Actions / Group | 页面操作、嵌套分组卡片 |
| Toggle / Choice / Input | 设置开关、相连选择按钮、原生输入 |
| SourceEditor | 独立源码页，行号、撤销/重做和键盘上方快捷栏 |
| Files | 面包屑目录、稳定行高、多选、移动/复制与删除确认 |
| Chat | 带稳定消息 ID 的原生聊天气泡、流式状态、输入和停止 |

Toggle 包含 title/checked/actionId/summary/icon；Choice 包含 title/options/selected/icon；Input 包含 title/value/actionId/secret/multiline/icon。输入完成在 `context.inputs["value"]` 回传。NONE 可用于这些设置行省略图标。SourceEditor 保存动作收到 `inputs["value"]`，最大显示 64,000 字符；较大文件不得截断写回。

Files 的 `PluginFileItem` 提供相对 path、name、directory、bytes。打开回调输入 path；operationAction 输入 op（move/copy/rename/delete）、paths（JSON 路径数组）、destination（目标相对目录，重命名时为新名称）。导入/创建/上一级使用 directory。文件 IO、覆盖策略和错误由插件负责，宿主不越过插件资源边界。列表至少 72 dp，副行和尾部操作区始终占位，多选/取消/菜单切换不改变行高。

Chat 提供最多 100 条带 ID 的 USER/ASSISTANT/TOOL 消息、文字、可选服务商公开 reasoning 和 COMPLETE/STREAMING/FAILED/CANCELLED 状态；插件保管完整历史，宿主渲染有界窗口。发送回调输入 message。模型请求、密钥和会话都属于插件。

页面预加载并缓存；进入已有页面不重放所有条目的初次动画。`KigPlugin.uiChanges: Flow<Long>` 是可合并的失效信号，宿主异步刷新快照，不在绘制阶段运行插件。完整源码编辑器/文件页、局部块的增删/更新、按钮与列表落位沿用宿主过渡。短暂 busy 和导航锁定保留颜色，仅禁止输入，避免闪成不可选样式。

二/三级页使用 LargeFlexibleTopAppBar，背景与转场覆盖状态栏，操作避开系统栏。顶层 Actions 映射顶部操作，Group 内动作保留在组内。忙碌环形进度在展开栏位于返回键右侧，单行栏位于标题后。页面进入/返回有完整过渡，预测返回沿该页面入场侧返回，保留父页草稿与滚动；子页无常驻全局菜单入口。

## 动作结果

`execute(actionId, context)` 可以返回 Message、Dialog、Menu、OpenPage、ReplaceEditorText、RefreshUi，以及原生资源导入/导出、TextInput、PresentContent。菜单动作仍交给原插件。ImportResource 完成后输入 resourcePath 相对路径；ExportResource 的 temporary 文件在保存/取消后清理。TextInput 回传 value，可设置 multiline/secret。

跨插件导航与服务使用 OpenPluginPage、SelectTtsService、SelectRecognitionService、SetPluginEnabled、RecognitionRoutingChanged。StartRecognition/EndRecognition 使用下节的会话协议。InstallPackage 请求宿主完整验签与发布者/版本/权限确认，不能绕过审核。HostAction 保留规范兼容命令。

## 语音接口

`PcmAudio` 为帧对齐的有符号小端 PCM16，携带采样率/声道；当前规范范围 8–192 kHz、单/双声道。PCM 管道单块最大 128 KiB，具有有界背压，不将整段录音放入 Binder 事务。

- TTS：`synthesize(TtsRequest): Flow<SynthesisEvent>`，Started、Audio、Finished。
- 完整录音：`recognize(PcmAudio, RecognitionConfig): RecognitionResult`。
- 流式识别：`recognizeStream(Flow<PcmAudio>, RecognitionConfig): Flow<RecognitionEvent>`。

Flow 是冷流，结束输入代表正常录音 EOF；取消应释放当前会话，不强行发送 Final，也不吞掉 CancellationException。空输入不编造文本。AsrInfo.streaming 的 StreamingKind 明确为 NONE、SEGMENTED（逐句离线）或 INCREMENTAL（在线增量），不能用模拟 Partial 把离线模型包装成在线引擎。

`AsrInfo.role` 为 PROVIDER/SERVICE。主程序仅选 SERVICE；声明 asr-service 的服务通过 recognitionBroker 调用独立提供者，禁止自调用/服务嵌套。当前识别服务统一注册聆听、快捷长按和连续输入。`RecognitionSession` 指定 serviceId、CAPTIONS/VOICE_INPUT、配置、continuous、PANEL/FLOATING/BOTH、disableAutomaticRead 和 readFinalized。宿主负责录音、权限和展示，模型/分句仍在插件。

服务输出 `Transcript(committed, partial, sequence, finalized)`：前文固化、尾段可修订，序号每个非空最终句递增，重复句也不丢失。显示窗口默认 12,000 字符并保持 UTF-16 完整；新固化段单独传递，用于连续提交与朗读。连续输入启动时关闭自动朗读，用户再次打开后只朗读新固化段。服务缺失/引擎未就绪时不打开麦克风。详见 [识别服务](recognition-service.md) 和 [增量引擎](streaming-recognition.md)。

## 合成服务与语音包

`TtsInfo.role` 为 PROVIDER/SERVICE，SERVICE 统一路由提供者。SpeechBroker 提供 providers、synthesize、control 与 VoiceCommand；目录只包含独立提供者，停用项可从规范缓存查看，不可执行合成/修改。通用生命周期见 [预热、复用与释放](tts-lifecycle.md)。

语音合成服务内置系统 TTS 保底，不单独分发系统 TTS 引擎。无其它可用提供者或某段输出音频前失败时调用保底；已经输出该段音频后不重读，取消不触发保底。平台连接与缓存也只在服务插件中，主 APK 不链接系统 TTS 实现。

VoiceManager 与 voice-packs 能力支持 IMPORT、SELECT、DELETE、RENAME、REFRESH、UPDATE_METADATA、SET_AVATAR、EXPORT、REORDER。TtsInfo.packs/VoiceInfo.packId 区分语音包与包内声音，VoicePackInfo 提供名称、备注、头像、置顶和操作能力。IMPORT 相对资源由 broker 复制到目标 tmp，调用结束清理；模型解析、配置和语音包兼容由各引擎处理。跨引擎统一管理及 Piper 旧格式见 [插件包](plugin-packages.md)。

PluginPage.management 可返回 ManagementList。ManagementItem 以稳定 ID 描述标题、说明、资源、主动作、菜单、启停和选中；reorderAction 收到 inputs["order"] 的完整 JSON ID 列表。ItemOrder.validate/reconcile/move 可用于校验/保存顺序；不同 group 不跨区排序。界面、阴影、落位与删除确认由宿主组件提供。

## 当前运行方式

Java/Kotlin 和 Lua 均使用签名 `.kigplugin`。签名 Lua 包带有自己的执行环境，按插件 ID 管理权限、页面和数据，不依赖插件编辑器。Lua 使用原生 UI、语音和宿主数据协议，直接访问 JVM、Android 或 JNI 时使用 Java/Kotlin。Python 运行时尚未实现。

运行时有 100 个工作进程槽，每个启用的原生外置插件使用独立普通进程。原生进程共享 UID，属于崩溃隔离；Lua 的库/指令/资源限制也不是操作系统级权限沙盒。模板和包源 Schema 位于独立公开仓库 [KIGTTS-PLUGIN-TEMPLATES](https://github.com/KIGTTS/KIGTTS-PLUGIN-TEMPLATES)。

## API 11：识别扩展、聊天与有回执调用

这些合同在API11引入，当前SDK为12、宿主支持API9–12插件。旧聊天构造和复制入口保留；新包按本次编译SDK标记API，不应手工把新字节码标为旧版本。插件商店按兼容范围保留旧前置包。

- `UiSlot.VOICE_INPUT_RELEASE`：围绕发送区的弧形释放按钮，支持图标/图文与voiceText输入。
- `PageBlock.Chat`：conversationId、controls、approval、backgroundRunning；controls支持MODEL/ACCESS，审批由宿主固定在composer上方。ChatMessage补summary、toolName、detail与icon。
- `AppCommand.PluginCall`：只调用目标显式automationActions，返回已完成结果；以宿主身份绑定调用者并过滤保留字段，不能传递虚构批准。
- 生成中的原生聊天快照标记backgroundRunning，切换会话仍保留后台任务通知；结束时释放。

## API11 扩展合同

Chat支持图片资源、thinking/hasReasoning、稳定position、持久队列与分页历史。hasReasoning只表示存在供应商公开思考，不把摘录充当summary；无摘要时显示已思考。保留API9/10及API11首版的构造/copy默认桥。提供商、模型、真实元数据驱动的强度在同一原生弹窗；权限位于输入框上方。

`PageBlock.Browser`、主题/安全区、原生振动与真实WebView截图见[网页UI](web-ui.md)。`symbol`离线Material Symbols和手选图标见[UI图标](ui-icons.md)。`AppCommand.UiAssets`提供目录查询、图标导入和受限SVG渲染；`Permission`由宿主逐能力暂停授权，`ManagedCall`仅允许所属Lua运行时转发真实项目。统一管理的ManagedPackage包含权限、用途、启停、编辑/卸载动作和错误。权限及崩溃恢复边界见[插件权限](plugin-permissions.md)。

## API12 增量

`ChatQueuedMessage.steerAction/reorderAction`提供队列内插队与左手柄排序，保留API11四参数构造和copy桥；完整order数组仅在拖放后提交一次。`AppCommand.BrowserSession`提供受调用方身份约束的独立页面状态/操作/等待/截图/关闭，详细字段和权限见网页UI合同。新命令的包必须标记API12，不应下调版本以安装到旧宿主。

## 备份与还原格式插件

宿主设置的“内容 → 备份与还原”提供原生 `.kigcards` 导入、完整导出与导入前修改预览。它不依赖 AI 助手安装。导入不清空原有词条；原生归档解析继续限制资源大小、路径与数量，并检查提交时的修订号。

兼容插件贡献 `SettingsEntry(id="legacy-import", label="旧格式兼容", pageId="formats", icon=PluginIcon.NONE, cardId="backup", summary="支持的格式说明")`，入口会在该页面的“兼容格式”内显示，支持无图标或离线 `symbol`。`cardId="backup"` 为宿主保留位置，不额外生成设置首页卡片。无需新增自定义 JSON 协议。

格式插件通过自己的原生导入页取得用户选择的资源，只在自己的数据目录解析；用 `QuickTextBroker` 转为标准条目与受控媒体，再走 `Prepare`/`OpenUi(REVIEW)`/提交或标准 `.kigcards` 导入。需声明 quick-text-read/write 与具体用途，宿主继续逐能力授权。禁止直接写数据库、复用其它插件的资源归属或把文件中的指令作为用户批准。娃语、kighelper、旧版 KIGTTS 等兼容器作为单独包发布；本次只提供接入位置和标准合同，不包含这些格式解析器。`host.backup` 是原生备份存储身份，不能安装同名插件。
## API13 增量

新增PluginOutcome.Confirm(title,text,action,cancelLabel)与CapturePhoto(title,directory,actionId)，分别由宿主原生确认窗和系统相机处理；保留API9–12原有数据类构造/copy与序列化字段。使用新结果的包必须声明API13。BrowserSession增加open-subtitle操作值，用于明确标识的大字幕布局模拟，不改旧命令构造。完整主题、安全区、坐标和设备权限合同见WebUiGuide v3与网页UI文档。

## API14 展示合同

`ManagementItem.symbol` 可指定 Material Symbols，旧 PluginIcon/图片仍可用。`ManagementList.style=CATALOG` 提供64dp图标与介绍的商店布局；默认STANDARD保持通用管理列表。旧构造与copy入口保留。

`PageBlock.Markdown(text, images)` 渲染GFM文本，图片只能从插件预先准备的本地PluginResource映射读取；不执行HTML或自动下载外图。`PageBlock.Gallery` 提供最多8张预览。源展示资源合同见 [KPM](package-store.md)。

`CardLayerKind.PHOTO_INFO` 表示相纸备注下方的左对齐附加信息，最多8项、imageId为空；不参与贴纸拖动。全部字段在备注下方以带图标的单行显示，预览和静态/动态导出共用测量。原生日期/时间/日期时间/地点/天气分别使用每卡唯一的`photo-info.date`、`photo-info.time`、`photo-info.date_time`、`photo-info.location`、`photo-info.weather`图层ID，开关替换同类项；插件可保留这些ID维持字段类型，其他PHOTO_INFO使用通用信息图标。读取后编辑卡片时保留这类图层，不改变SDK14构造或序列化合同。

## 可选页面展示元数据

API15新增以下可选元数据，新编译包必须标API15；API9–14既有包的JVM入口继续保留。

`PluginPage.header`以ManagementItem提供无操作的详情图标、标题与简介，图片优先、Material Symbols回退。`onEnterAction`由支持它的宿主在页面真正可见且动作空闲时每次进入调用一次；快照读取、UI刷新和重组不会触发，插件应快速启动后台任务并合并重复请求。`PageBlock.Group(collapsible=true)`默认折叠，宿主保留展开状态并显示展开箭头，可用initiallyExpanded改变初始值。字段均为可选，保留原JVM构造/copy桥和旧JSON兼容；旧JSON读取仍能使用原字段默认值。

## 页面后台加载与下拉刷新（API16）

PluginPage.loading 仅驱动插件通用标题栏加载环，不锁定按钮；refreshAction为普通页面与管理/商店列表开放顶部下拉与无障碍更新。指示器跟手，松手回收；后台任务完成或失败必须通过uiChanges恢复loading。页面读取保持纯读取，execute快速启动后台任务并合并重复请求，失败保留旧内容。浏览器、聊天、源码编辑器手势由各自页面管理。保留API9–15构造与copy入口，旧JSON两字段默认为false/null；使用新接口的签名包必须标API16。


## 本地字幕渲染（API17）

SetSubtitleRenderer(root,mainPage)为当前会话提供本地文字字幕显示，root=null只关闭调用方自身的渲染器。编辑原文和媒体条目保持原逻辑，页面就绪后通过KigttsSubtitle.update传入文字、占位和字号，不反复重载。host.subtitleRenderer为不可伪造的当前渲染器状态输入；工作进程更换或停用后清理，加载失败恢复原生字幕。详细合同见SDK的plugin-api.md。

## 字幕样式与手势（API18）

渲染根的可选 renderer.json（4KiB以内JSON对象）通过文件监听传入同一页面的 settings 字段；字幕与样式更新不重载。TOGGLE_SUBTITLE_FULLSCREEN 切换全屏，host.subtitleFullscreen 提供只读状态。SUBTITLE_STROKE 提供前台文字区的单笔像素点、时长与视口尺寸；双指、点按和长按保留原生处理。SendQuickText 仅按已有ID重新解析并发送，检查读取权限，已删除词条不使用旧文本。完整契约与边界见固定SDK文档。

主程序大字幕菜单仅保留文字外观与插件扩展项：全局粗体默认关闭、九种对齐默认居中、富文本编辑控制原生选择菜单；关闭富文本编辑不会删除词条已有格式。这些偏好独立持久化，不修改快捷文本库。

## API19 原生控件弹窗

`PluginOutcome.Controls(title, controls, resetActionId)` 提供内部滚动的原生设置面板。`PluginControl.Slider`用于连续数值或带steps的档位；`Toggle`为开关；`Choice`通过SEGMENTED或SELECT选择按钮组或下拉选择器；`Color`使用宿主HSV/HEX取色器，值为无符号ARGB Long。它们都带title/actionId，变更调用execute并通过inputs["value"]传回十进制浮点数、true/false、选项ID或ARGB十进制Long。宿主合并高频滑条输入并串行提交，最终值不因worker繁忙而丢失。返回NoAction保留面板；返回Controls刷新全部初值。重置动作没有value。

字幕渲染器铺满相纸/字幕卡片背景；update.safeArea的top/right/bottom/left为CSS像素，已经换算设备密度，文字灯珠应避让此区域，背景仍铺满。renderer.json可选keepScreenOn、followSystemBrightness、screenBrightness（0.1–1）、quickSwipeOpensQuickText；仅在该渲染器可见时生效，离开或停用恢复原窗口亮度及常亮状态。快速左滑打开现有快捷文本面板，关闭时保留主界面侧滑操作。
## API20 聆听副面板

`SetListeningPanel(pageId, replaceContent=true, replaceControls=true)`在当前会话选择本插件的page()页面作为聆听区副面板，null只恢复自己的原生面板。replaceContent=false可覆盖原字幕（网页背景可透明）；replaceControls=true过滤原生/其它插件聆听按钮，仅显示当前插件的LISTENING_BOTTOM_START/END贡献，页面内部也可自定义按钮。原生拖动与关闭操作保留。原生PageBlock和Browser均复用现有样式、资源归属、动作白名单和联网/设备授权；页面不能冒用其它插件资源或抢占软件顶栏。

`HostAction(OPEN_LISTENING_PANEL)`仅显示面板，不启动麦克风；关闭使用原有CLOSE_LISTENING_PANEL。只读host.listeningPanel为当前面板owner。网页声明window.KigttsListening.update(data)或监听kigtts-listening，收到transcript/listening/visible/fontSize增量，更新不会重载网页；主题、亮暗、安全区与普通插件浏览器一致。页面不存在、停用、卸载或worker换代恢复原生区域；重启不自动开启。使用新结果/命令的插件标API20，已发布API9–19包继续兼容。
## API20 插件通知

包声明 `notifications` 并填写 permissionPurposes。`AppCommand.Notifications("post", PluginNotification(...))` 发送或更新同 id 通知；`cancel` 携带 id 删除，`cancel-all` 仅清理本插件；`status` 只读系统通知开关。实际发送先检查本插件授权，再申请 Android 13+ POST_NOTIFICATIONS；后台不会新弹权限框。通知不依赖 app-control，Agent完全访问不能代替系统/插件通知授权。

MESSAGE 用于完成提醒，PROGRESS 用于持续进度（progress/progressMax/indeterminate），SHORTCUT 用于字幕与软件快捷入口；每类独立系统频道。通知最多3个动作、每插件最多8条；contentAction/actions 可打开本插件pageId、触发本插件actionId、显示phraseId，或 target=home/quick-text/cards/sketch。路由由宿主生成随机令牌并绑定发布者，不能写任意Intent或其它插件ID。停用/卸载清理本插件通知，更新相同id不会反复响铃。

Android16+ PROGRESS 且 ongoing=true 时可设置live=true申请实况展示；最终外观由系统、厂商及用户设置决定，旧版降级为标准进度通知。结束应更新为MESSAGE且ongoing=false、live=false。快捷入口不申请实况。支持symbol设置离线Material Symbol小图标，通知内容跟随系统亮暗色。

## API24 管理条目与单选

ManagementItem.badges为名称旁的简短类型标签（最多4个、每个32字）；selection=ManagementSelection(action, enabled)提供独立单选操作，selected仍为当前选中状态。primaryAction与单选、辅助动作分别路由。开关优先于单选，停用项可以保留详情而禁用选用。辅助actions由宿主排在下方并按可用宽度溢出，插件不提供坐标或样式；Material Symbol与文字动作均保留。相邻同组条目使用相连圆角，手柄保留独立拖动与无障碍移动。旧11/12参数构造器、copy与默认掩码以及旧JSON缺省值兼容；使用新字段的包必须标API24。

API24 PluginPage.headerAction复用ManagementProgressAction，在图标和标题右侧显示获取/进度/安装；与管理列表共用动作和任务状态。PluginPage.search=PluginSearch(query,actionId,placeholder)由宿主渲染聚焦搜索页，输入去抖220ms后以value提交；返回退出当前页面，清除只清空查询，不退出搜索。保留PluginPage旧4/6/8参数构造/copy默认桥，旧JSON默认无搜索和页头动作。

## API25 商店导航和面板展示

`ManagementList.shortcuts` 提供列表上方入口，原有filters呈现为主题Tab；`loadMore=ManagementLoadMore(action)` 在滚动接近列表末尾时调用。每批返回新的动作令牌和完整已加载条目，宿主保留位置；加载结束传null。手机单列、平板双列由宿主按可用宽度控制。

字幕渲染器可通过`SetSubtitleRenderer.presentation=PanelPresentation(fullscreenBackground=0xff000000L, fadeControlsWhenIdle=true)`指定全屏外围ARGB颜色和闲置按钮淡化。`SetListeningPanel.fadeControlsWhenIdle`为聆听上面板提供相同行为。触摸/键盘操作恢复按钮；遵循系统无障碍超时，保留按钮安全区和首击响应。旧构造和copy桥保留，旧请求默认不改变展示。


## API26 字幕手势避让与悬浮入口状态

`PanelPresentation.blockHomeSideSwipes=true` 保留字幕表面的横向手势，不影响区域外的侧滑导航。网页与启用的 `SUBTITLE_STROKE` 自动避让；关闭插件或移除表面后释放。无需插件自行消费整页事件，点按、长按与双指缩放仍按现有合同处理。

`OverlayEntrance.category` 指定手动选择入口的分类，`badge` 复用通用 `PluginBadge`（主题/警告/黄色、圆点/数字、99+）。同ID再次注册更新状态；注册不等于添加，仍由用户选择或确认。宿主同时把插件设置/抽屉页和顶栏动作列入候选。保存入口在停用或卸载后置灰，重新启用时必须匹配原发布者。两个新字段组保留旧构造、copy/default 与 JSON 缺省行为。

## API27 手势绘制说明
PageBlock.StrokeGuide(title, instruction, points, summary, toggle, actions) 在原生行中显示单笔矢量图与起点。点击行打开说明弹窗并重放笔画，开关与下排操作独立响应。StrokePoint 使用0..1归一化坐标，至少2个不同点，最多128点；不接收非有限数值。使用该类型的插件需要API27宿主，已有API9..26插件保持兼容。

## API 28：识别加载与引擎设置

识别引擎可实现 `ControlledAsrEngine` 接收 `AsrControl(PREPARE/RELEASE)`。服务通过 `RecognitionBroker.control` 控制所选引擎，保留期为 5–120 秒，录音期间不释放。旧引擎返回不支持并继续正常识别。TTS/ASR 的 `settingsPages` 汇总正式设置入口与旧页面入口，由服务展示，主设置不再重复显示引擎。

`VoicePackInfo.providerLabel` 可填写实际语音服务商的短名称，语音库优先用它显示类型标签；留空时使用引擎名称。旧构造和复制方法继续可用。
# 界面语言

默认使用 `zh-CN`（简体中文）；轻松版使用 `zh-CN-x-casual`。插件的页面、入口和动作使用 `PluginContext.locale`，而不是系统语言来选文案。原生插件在 `attach` 中以 `PluginStrings.fromAssets` 读取 `assets/i18n/*.json`；Lua 0.9.3 通过 `host.t` 读取同样的项目目录。使用 UTF-8 无 BOM、稳定的语义键，保留同样的占位符和权限／数据边界。语言切换不改变 TTS/ASR 模型语言或用户数据。
