package com.kigtts.engines.recognitionservice

import com.kigtts.plugin.api.*

internal fun recognitionServicePage(id: String, settings: RecognitionServiceSettings, broker: RecognitionBroker,
    context: PluginContext, serviceId: String): PluginPage? {
    fun t(key: String) = RecognitionCopy.text(key, context.locale)
    fun name(provider: AsrProvider) = if (provider.pluginId == SYSTEM_RECOGNITION_ID) t("system")
        else RecognitionCopy.engineName(provider.pluginId, provider.name, context.locale)
    val all = settings.ordered(broker.providers()); val selected = settings.current(all)
    if (id == "manager") return PluginPage(id, t("settings"), buildList {
        if (context.recognitionServiceId != serviceId) add(PageBlock.Actions(listOf(PageAction("activate", t("activate"), PluginIcon.MIC))))
        add(PageBlock.Group(t("recognition"), listOf(PageBlock.Input(t("engine"), selected?.let(::name) ?: t("disabled_short"), "engines", icon = PluginIcon.MIC))))
        add(PageBlock.Group(t("voice_input"), listOf(
            PageBlock.Toggle(t("quick_input"), settings.voiceInput, "voice-input", t("quick_input_hint"), PluginIcon.MIC),
            PageBlock.Toggle(t("continuous"), settings.continuousInput, "continuous-input", t("continuous_hint"), PluginIcon.HEARING))))
        add(PageBlock.Group(t("loading"), listOf(
            PageBlock.Toggle(t("keep_loaded"), settings.resident, "resident", t("keep_loaded_hint")),
            PageBlock.Slider(PluginControl.Slider(t("idle_time"), "idle-seconds", settings.idleSeconds.toFloat(), 5f, 120f, steps = 22, suffix = t("seconds"))))))
    })
    if (id == "engines") return PluginPage(id, t("choose_engine"), listOf(PageBlock.Group("", listOf(
        PageBlock.Input(t("market_engines"), "", "market-engines", symbol = "storefront")))),
        ManagementList("recognition-engines", listOf(
            ManagementItem("recognition-disabled", t("disable"), "", PluginIcon.CLOSE, selected = selected == null, group = "routing",
                primaryAction = "disable-recognition", selection = ManagementSelection("disable-recognition"))
        ) + all.sortedBy { it.pluginId != SYSTEM_RECOGNITION_ID }.map { provider ->
            val subtitle = when {
                provider.pluginId == SYSTEM_RECOGNITION_ID -> if (provider.info.availability == EngineAvailability.READY)
                    t("system_hint") else t("system_unavailable")
                !provider.enabled -> t("off")
                provider.info.availability == EngineAvailability.READY -> t(recognitionKindKey(provider.info.streaming))
                else -> t("needs_setup")
            }
            val active = provider.pluginId == selected?.pluginId
            val pages = if (!provider.enabled) emptyList() else provider.settingsPages.map { page ->
                PageAction("settings/${provider.pluginId}/${page.id}", page.title, page.icon)
            }
            // Unconfigured providers cannot become active until their resources are installed.
            val openSettings = active || provider.info.availability != EngineAvailability.READY
            val action = pages.firstOrNull()?.id?.takeIf { openSettings } ?: "select/${provider.pluginId}"
            ManagementItem(provider.pluginId, name(provider), subtitle, PluginIcon.MIC, selected = active,
                primaryAction = action, selection = ManagementSelection(action), actions = pages)
        }, emptyText = t("empty")))
    return null
}
private fun recognitionKindKey(kind: StreamingKind) = when (kind) {
    StreamingKind.INCREMENTAL -> "incremental"
    StreamingKind.SEGMENTED -> "segmented"
    StreamingKind.NONE -> "batch"
}
