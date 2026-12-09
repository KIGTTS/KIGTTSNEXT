package com.kigtts.next.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.kigtts.next.state.Destination
import com.kigtts.next.state.SettingsCategory
import com.kigtts.next.sharing.CLOUD_SHARING_ENABLED
import com.kigtts.next.ui.components.vector
import com.kigtts.plugin.api.PluginContext
import com.kigtts.plugin.api.PluginRegistry
import com.kigtts.plugin.api.SettingsEntry

internal data class SettingsLink(val id: String, val title: String, val summary: String,
    val icon: ImageVector?, val destination: Destination, val badge: com.kigtts.plugin.api.PluginBadge? = null)
internal data class SettingsCard(val id: String, val title: String, val subtitle: String,
    val links: List<SettingsLink>)

/** Formal entries share native cards. Old plugins retain their page entrances until rebuilt. */
internal fun settingsCards(registry: PluginRegistry?, context: PluginContext,
    copy: (key: String, fallback: String) -> String = { _, fallback -> fallback }): List<SettingsCard> {
    val reserved = linkedMapOf(
        "sharing" to ("分享与收藏" to ""),
        "appearance" to ("外观与交互" to "调整显示效果和操作反馈"),
        "audio" to ("音频" to ""),
        "content" to ("内容" to ""),
        "extensions" to ("功能与扩展" to ""),
        "about" to ("关于与反馈" to ""),
    )
    fun category(id: String, category: SettingsCategory, icon: ImageVector): SettingsLink {
        val key = "settings.category.${category.name.lowercase()}"
        return SettingsLink(id, copy(key, category.title),
            category.summary.takeIf(String::isNotEmpty)?.let { copy("$key.summary", it) }.orEmpty(),
            icon, Destination.SettingsDetail(category))
    }
    val native = mapOf(
        "sharing" to buildList {
            if (CLOUD_SHARING_ENABLED) add(SettingsLink("face-receive", copy("settings.face_receive", "面对面接收"), "", Icons.Default.MoveToInbox, Destination.Settings))
            add(SettingsLink("contact-favorites", copy("nav.favorites", "扩列收藏夹"), "", Icons.Default.Bookmarks, Destination.ContactFavorites))
        },
        "appearance" to listOf(category("appearance", SettingsCategory.APPEARANCE, Icons.Default.Palette),
            category("feedback", SettingsCategory.FEEDBACK, Icons.Default.Vibration),
            category("quick-actions", SettingsCategory.QUICK_ACTIONS, Icons.Default.Bolt),
            category("overlay", SettingsCategory.OVERLAY, Icons.Default.BubbleChart)),
        "content" to listOf(SettingsLink("web", copy("web.clear_data", "清除网页数据"), copy("web.data_hint", "清除网页登录信息、存储和缓存"),
            Icons.Default.DeleteSweep, Destination.SettingsDetail(SettingsCategory.WEB)),
            category("camera", SettingsCategory.CAMERA, Icons.Default.PhotoCamera),
            category("backup", SettingsCategory.BACKUP_RESTORE, Icons.Default.SettingsBackupRestore)),
        "extensions" to listOf(SettingsLink("plugins", copy("nav.plugins", "插件管理"),
            copy("settings.plugins.summary", "管理插件"), Icons.Default.Extension, Destination.Plugins),
            category("experimental", SettingsCategory.EXPERIMENTAL, Icons.Default.Science)),
        "about" to listOf(category("about", SettingsCategory.ABOUT, Icons.Default.Info)),
    )
    data class Feature(val pluginId: String, val entry: SettingsEntry)
    val features = registry?.plugins.orEmpty().filterNot { it.descriptor.id == com.kigtts.next.state.NATIVE_BUILDER_ID }.flatMap { plugin ->
        val contributions = plugin.contributions(context)
        val formal = contributions.settingsEntries
        val formalPages = formal.map { it.pageId }.toSet()
        val legacy = contributions.drawerEntries.filter { it.pageId !in formalPages }.distinctBy { it.pageId }
            .map { SettingsEntry(it.id, it.label, it.pageId, it.icon) }
        (formal + legacy).filterNot { it.cardId == "backup" }
            .mapNotNull { routedSettingsEntry(plugin, it, context) }.map { Feature(plugin.descriptor.id, it) }
    }.sortedWith(compareBy({ it.entry.order }, { it.pluginId }, { it.entry.id }))
    // Custom plugin sections precede About, which is always the last settings entry.
    val ids = (reserved.keys - "about") + features.map { it.entry.cardId }.distinct().filterNot(reserved::containsKey) + "about"
    return ids.mapNotNull { id ->
        val entries = features.filter { it.entry.cardId == id }
        val pluginLinks = entries.sortedBy { if (it.pluginId == "tools.package-store") 0 else 1 }.map { (pluginId, entry) ->
            SettingsLink("plugin/$pluginId/${entry.id}", entry.label, entry.summary, if (entry.icon == com.kigtts.plugin.api.PluginIcon.NONE && entry.symbol == null) null else entry.icon.vector(entry.symbol),
                Destination.PluginPage(pluginId, entry.pageId), entry.badge)
        }
        val links = if (id in setOf("extensions", "about")) pluginLinks + native[id].orEmpty() else native[id].orEmpty() + pluginLinks
        if (links.isEmpty()) null else {
            val heading = reserved[id]?.let { (title, summary) ->
                copy("settings.section.$id", title) to summary.takeIf(String::isNotEmpty)
                    ?.let { copy("settings.section.$id.summary", it) }.orEmpty()
            } ?: (entries.first().entry.cardTitle.ifBlank { copy("settings.section.extension_default", "扩展") } to "")
            SettingsCard(id, heading.first, heading.second, links)
        }
    }
}

/** Compatibility plugins own their format page, while the host owns the common entrance. */
internal fun backupSettingsLinks(registry: PluginRegistry, context: PluginContext): List<SettingsLink> =
    backupSettingsCards(registry, context).flatMap { it.links }

internal fun backupSettingsCards(registry: PluginRegistry, context: PluginContext): List<SettingsCard> =
    registry.plugins.flatMap { plugin -> runCatching { plugin.contributions(context).settingsEntries }.getOrDefault(emptyList())
        .filter { it.cardId == "backup" }
        .map { plugin.descriptor.id to it } }
        .sortedWith(compareBy({ it.second.order }, { it.first }, { it.second.id }))
        .groupBy { (pluginId, entry) -> pluginId to entry.cardTitle.ifBlank { "兼容格式" } }
        .map { (group, entries) -> SettingsCard("plugin/${group.first}/${group.second}", group.second, "",
            entries.map { (pluginId, entry) -> SettingsLink("plugin/$pluginId/${entry.id}", entry.label, entry.summary,
            if (entry.icon == com.kigtts.plugin.api.PluginIcon.NONE && entry.symbol == null) null else entry.icon.vector(entry.symbol),
            Destination.PluginPage(pluginId, entry.pageId), entry.badge) }) }
