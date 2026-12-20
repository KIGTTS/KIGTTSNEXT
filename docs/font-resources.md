# 字体资源

## 2026-12-20 IBM Plex Sans

在拓展市场搜索 `IBMPlexSans` 可找到三款。简体中文选 [IBM Plex Sans SC](https://github.com/IBM/plex/tree/ba3013d72a8419a22c758cc51c44e04ac7ea565b/packages/plex-sans-sc)，繁体中文选 [IBM Plex Sans TC](https://github.com/IBM/plex/tree/ba3013d72a8419a22c758cc51c44e04ac7ea565b/packages/plex-sans-tc)。两个中文包 1.0.1 均提供 100、200、300、400、450、500、600、700 八个静态字重，使用 IBM 官方 TTF 原件并附带同一提交中的 OFL 1.1。预览与图标直接取自各自的字库。

原 IBM Plex Sans 西文可变字重包不含汉字，保留原签名和 100–700 字重。中文包单独安装，可与西文版共存，不会自动切换当前字体。

支持多字重资源包的主程序会将八个字重合并为一个条目。已公开的主程序 1.0.3 只读取资源包的 Regular 文件，可下载[简体 ZIP](https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Fonts/resolve/master/families/IBMPlexSansSC.zip?view=false)或[繁体 ZIP](https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Fonts/resolve/master/families/IBMPlexSansTC.zip?view=false)，解压后在「外观 → 字体 → 导入字体」中一次选中全部八个 TTF。

## 2026-12-02 特色中文字体

字体库从 40 款增加到 48 款，四个单独列出的官网导入入口已移除。新条目均保留上游 TTF 原件、OFL 1.1 和来源链接，资源包仍用 1.0.0、构建号 10000、API 1。

| 字体 | 字形特点 | 上游 |
| --- | --- | --- |
| 辰宇落雁體 | 细笔原子笔手写 | [辰宇落雁體](https://github.com/Chenyu-otf/chenyuluoyan_thin) |
| 狮尾四季春 | 三角形笔锋的标题宋体 | [狮尾四季春](https://github.com/max32002/swei-spring) |
| 狮尾 B2 宋朝 | 硬朗的复古宋体 | [狮尾 B2 宋朝](https://github.com/max32002/swei-b2-serif) |
| 內海字體 Lite | 圆笔繁中常用字 | [內海字體](https://github.com/max32002/naikaifont) |
| 黃令東齊伋體 | 明代刻本复刻，原始齐伋字形 | [齐伋体](https://github.com/LingDong-/qiji-font) |
| 萌神拼音手写体 | 汉字上方显示拼音 | [萌神拼音字体](https://github.com/MaruTama/Mengshen-pinyin-font) |
| 宅在家粉條甜 | 柔软圆笔手写 | [宅在家系列](https://github.com/FWHP-Enfun/Star-Love-Font) |
| 清松手寫體 4 | 粗笔 POP 手写 | [游清松](https://github.com/jasonhandwriting/JasonHandwriting) · [收录版本](https://github.com/max32002/JasonHandWritingFonts) |

武汉英雄体的公开声明授权用字制作设计成品，字体软件的再分发需另获许可，故未收入目录。 [字绘中国发布的免费使用声明](https://www.uisdc.com/hangye/wuhan-hero-font)

## 2026-12-02 字体库扩充与来源

字体库从 33 款增加到 40 款。已有思源黑体 CN，新增台湾繁体和韩文地区字形版本。新条目保留原字重范围或常规字面，全部使用正式资源格式 1.0.0、构建号 10000 和 API 1。旧版字体目录、旧包和发布记录继续可用。

| 字体 | 新增字面 | 上游 |
| --- | --- | --- |
| IBM Plex Sans | 可变字重 100–700 | [IBM Plex](https://github.com/IBM/plex) |
| 思源黑体 TW、KR | 可变字重 250–900 | [Adobe](https://github.com/adobe-fonts/source-han-sans) |
| 朱雀仿宋 | 常规字面 | [璇玑造字](https://github.com/TrionesType/zhuque/releases/tag/v0.212) |
| 文泉驿微米黑 | 常规字面 | [文泉驿项目](https://sourceforge.net/projects/wqy/files/wqy-microhei/0.2.0-beta/) |
| TikTok Sans | 可变字重 300–900 | [TikTok](https://github.com/tiktok/TikTokSans) |
| Chewy | 常规字面 | [Google Fonts](https://fonts.google.com/specimen/Chewy) |

朱雀仿宋、TikTok Sans 和 Chewy 从自由字体发现候选，使用上游发布文件和许可。文泉驿微米黑选择 Apache 2.0 许可，将原 TTC 的常规字面提取为可导入的 TTF，保留原始轮廓、字形映射、度量和名称表，随包提供版权和转换说明。Chewy 保留上游 Apache 2.0 原文，其余新包保留各自的 OFL 1.1。

每款已收录字体的简介提供官方项目和许可证链接，简中、繁中、英文、日文和韩文可见。

更新发布目录时需保留官方现有 `kpm/index.json` 与原签名包。构建器沿用旧发布记录，只为新增条目构建签名包，避免将历史包的旧 API 和构建号写成当前值。

## 2026-11-01 字体库扩充

商店字体库从 23 款增加到 33 款，新增刘建毛草、志莽行书、芫荽、jf open 粉圆、昭源黑体 HK、Chocolate Classical Sans、WDXL Lubrifont 简体、霞鹜文楷 TC、寒蝉全圆体与俐方体 11 号。新增字体均使用上游原始 OFL 1.1 字体文件，保留许可，固定上游提交及 SHA256；昭源黑体 HK 保留可变字重。

独立字体仓库可通过 `licenseUpstream` 指定原始许可。仓库直链须与许可固定在同一提交，发布资产须使用同一仓库的正式标签及固定字节哈希。图标继续由实际“永”字轮廓生成主题色 SVG。

API32 将字体作为 KPM 的 `FONT` 资源。每包一个 TTF/OTF，通过 `content.json.payload` 引用，随包保留原字体许可；文件上限 40 MB。

宿主核对发布者、签名和载荷哈希后，再验证并复制字体到外观素材库。相同文件按内容去重；添加不会切换当前字体，也不注册插件。用户在“设置 → 外观 → 字体 → 我的字体”中选择，继续使用原有字高规范化。

字体页保留本地导入；商店处于可用状态时展示“从商店获取”。首次进入先确认字体来源，之后直接进入字体分类。

独立字体源地址：

<https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Fonts/resolve/master/kpm/index.json?view=false>

旧字体目录 `index.json` 保留，旧版本仍可使用。KPM 预览使用源中的 SVG 轮廓字形，浅底深字，亮暗模式均可读。构建统一 LF，以公开下载返回的字节核对 SHA256。

```powershell
python tools/Build-FontSource.py
python tools/Build-FontKpmSource.py --private-key <本地签名私钥路径>
python tools/Publish-FontSource.py
```

第二步也可直接使用已经缓存且校验通过的旧字体目录，不必重新下载上游字体。发布器先上传素材与签名包，再更新 KPM 和旧目录，并逐文件验证公开下载。

回归覆盖签名导入、重复添加去重、保持当前字体、无插件管理条目、损坏字体拒绝、旧 API 拒绝，以及商店入口显示条件。实机操作验收由用户进行。

## 可变字重

选中带 `wght` 轴的字体后，字体列表显示“字重”和“恢复默认”。滑条使用字体文件自己的范围，按 10 调节并限制端点；默认值也来自文件。静态字体不展示滑条，原有字体配置缺少字重字段时使用 400。字重随外观设置保存，作用于界面、字幕与预览；标题与粗体保留相对字重层级。

宿主只读取有边界检查的 sfnt/fvar 记录，字体构造与 Compose 预加载在 IO 线程完成。更新时保留已显示的字形，沿用可见字高规范化。字体列表预览使用独立文字规格，避免重复叠加主题字高。

2026-10-27 字体源新增 9 款，总计 11 款：Noto Sans 简体中文、马善政毛笔楷书、Noto Serif 简体中文、站酷小薇体、站酷快乐体、站酷庆科黄油体、龙藏手书、Nunito、Roboto、JetBrains Mono、Noto Sans 日文。6 款可变字体提供源文件轴范围；每包保留其上游 OFL 原文。已发布的字体字节、版本和签名包保持不变。

字体条目图标由实际字体的字形轮廓生成 SVG：中文“永”、英文“Aa”、日文“あ”，不依赖手机已有字体。图标保留统一浅色圆角底和深色字形，预览图继续使用各字体样张。上游提交及字体/许可哈希固定于 `distribution/font-sources.json`。

发布器已上传并核对全部 69 个公开文件（字体、许可、轮廓预览、字形图标、签名资源包与目录）的 SHA256。11 个包的签名、载荷及许可均再次校验通过，图标已渲染检查。公开下载校验记录位于 `.tools/font-source-verified.json`。

2026-10-29：字体图标改为无背景的真实字形 SVG，并通过 icon.monochrome 注册为主题色图标。字重调整改为单独弹窗，字体列表使用分段列表与侧滑操作。此次只更新图标素材与目录，已发布字体包保持不变。

2026-10-30：从老 KIGTTS 字体下载源迁入 12 款 OFL 字体，总计 23 款：思源黑体 CN、思源宋体 CN、得意黑、霞鹜文楷 GB 屏幕阅读版、缝合像素字体 12px 简体、小赖字体、荆南缘默体、荆南麦圆体、霞鹜漫黑、霞鹜臻楷 GB、悠哉字体、铁蒺藜体。思源两款保留 250–900 可变字重；悠哉本次收录原版 Regular。未修改字体或授权文件，不重复已有字体，不涉及旧时钟字体。

迁移来源、版本、原始字体/授权 SHA256 和相对文件路径记录于 `distribution/font-sources.json`。首次迁入可指定旧源导出目录；发布后，构建器可从新字体源的镜像重建。路径限制与哈希校验同样适用于本地输入，不能用另一份字体或许可证替换。

```powershell
python tools/Build-FontSource.py --legacy-folder <旧字体资源目录>
python tools/Build-FontKpmSource.py --private-key <本地签名私钥路径>
python tools/Verify-FontSource.py
python -m unittest discover -s tools/tests
python tools/Publish-FontSource.py
```

验证工具检查每包签名、发布者、所有载荷哈希、OFL 原字节、可变轴及主题色轮廓图标，并生成字形联系表。签名字体包已存在时，构建器逐字节核对且拒绝覆盖不同内容的同版本包。
