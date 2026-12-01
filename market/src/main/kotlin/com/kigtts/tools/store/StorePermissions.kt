package com.kigtts.tools.store

import com.kigtts.plugin.api.PageBlock
import com.kigtts.plugin.api.PluginStrings

internal fun validatePermissions(release: PackageRelease) {
    val permissions = release.permissions
    require(permissions == null || permissions.size <= 32 && permissions.distinct().size == permissions.size &&
        permissions.all { it.matches(Regex("[a-z][a-z0-9-]{0,79}")) }) { "权限列表无效" }
    require(release.permissionPurposes.size <= 32 && release.permissionPurposes.all { (id, purpose) ->
        id in permissions.orEmpty() && purpose.length in 1..600
    }) { "权限用途需对应已声明权限" }
    require(release.permissionPurposeLocalizations.size <= 16 && release.permissionPurposeLocalizations.all { (tag, purposes) ->
        tag.matches(Regex("[a-zA-Z]{2,8}(-[a-zA-Z0-9]{1,8}){0,5}")) && purposes.keys.all { it in release.permissionPurposes } &&
            purposes.values.all { it.isNotBlank() && it.length <= 600 }
    }) { "权限用途翻译需对应已声明权限" }
}

/** Null is an older source, not evidence that a package has no permissions. */
internal fun permissionDetails(release: PackageRelease?, copy: StoreCopy = StoreCopy.Chinese): PageBlock.Group {
    val content = when {
        release?.permissions == null -> listOf(PageBlock.Text(copy.text("permission.unknown")))
        release.permissions.isEmpty() -> listOf(PageBlock.Text(copy.text("permission.none")))
        else -> {
            val purposes = PluginStrings(release.permissionPurposeLocalizations + ("zh-CN" to release.permissionPurposes))
            release.permissions.flatMap { id -> listOf(
                PageBlock.Text(permissionName(id, copy), heading = true),
                PageBlock.Text(purposes.text(id, copy.locale, fallback = copy.text("permission.request_later")))
            ) }
        }
    }
    return PageBlock.Group(copy.text("permission.details"), content, collapsible = true)
}

private fun permissionName(id: String, copy: StoreCopy): String {
    val key = when (id) {
        "tts", "speech-service" -> "tts"
        "asr-batch", "asr-segmented", "asr-incremental", "asr-service" -> "asr"
        else -> id
    }
    val translated = copy.text("permission.$key")
    return if (translated == "permission.$key") id else translated
}
