package com.kigtts.tools.store

import com.kigtts.plugin.api.OfficialPluginSource

internal val marketSourcePresets = listOf(
    SourceRecord("kigtts-official", OfficialPluginSource.URL, OfficialPluginSource.NAME, catalogId = OfficialPluginSource.ID),
    SourceRecord("kigtts-resources", "https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Resources/resolve/master/index.json?view=false",
        "KIGTTS 资源", catalogId = "kigtts.resources"),
    SourceRecord("kigtts-expressions", "https://modelscope.cn/datasets/LHTSTUDIO/KIGTTS-Resources/resolve/master/expressions.json?view=false",
        "KIGTTS 面部贴纸", catalogId = "kigtts.expressions"),
    SourceRecord("kigtts-fonts", FONT_SOURCE, "KIGTTS 字体库", catalogId = "kigtts.fonts"),
)

/** Accept only the preset's catalog path and the download-view URL variants. */
internal fun SourceRecord.matchesPresetAddress(address: String): Boolean {
    if (address == url) return true
    if (!url.startsWith("https://modelscope.cn/") || !url.endsWith("?view=false")) return false
    val bare = url.removeSuffix("?view=false")
    if (address == bare) return true
    val alternate = bare.replaceFirst("https://modelscope.cn/", "https://www.modelscope.cn/")
    return address == alternate || address == "$alternate?view=false"
}
