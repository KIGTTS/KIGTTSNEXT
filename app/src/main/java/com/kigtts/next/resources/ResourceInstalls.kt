package com.kigtts.next.resources

import com.kigtts.next.state.AppViewModel
import com.kigtts.next.state.ExternalFileType
import com.kigtts.next.state.ExternalFileTypes
import com.kigtts.plugin.api.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import java.io.File
import java.util.UUID

internal data class ResourceInstallPrompt(val token: String, val archive: ResourceArchive, val busy: Boolean = false,
    val error: String? = null, val voiceType: ExternalFileType? = null)
private data class ResourceReceipt(val owner: String, val state: String, val message: String = "")

/** Caller-bound receipts report real import results, independently of plugin installation metadata. */
class ResourceInstalls(private val model: AppViewModel, private val scope: CoroutineScope) {
    private val lock = Mutex()
    private val receipts = java.util.concurrent.ConcurrentHashMap<String, ResourceReceipt>()
    private val mutable = MutableStateFlow<ResourceInstallPrompt?>(null)
    @Volatile private var importing: Job? = null
    internal val prompt = mutable.asStateFlow()
    suspend fun request(owner: String, command: AppCommand.ResourcePackage): AppReply = lock.withLock {
        if (command.operation == "status") return@withLock status(owner, requireNotNull(command.token))
        require(command.operation == "install")
        if (mutable.value != null || importing?.isActive == true) return@withLock AppReply.Failure("BUSY", "请先完成当前资源的导入")
        val source = requireNotNull(command.source)
        require(source.pluginId == null || source.pluginId == owner) { "只能导入插件自己的资源" }
        val file = requireNotNull(model.pluginManager.paths.existingResource(owner, source.path))
        val token = UUID.randomUUID().toString()
        val directory = File(model.getApplication<android.app.Application>().cacheDir, "kpm-imports/$token")
        val prompt = withContext(Dispatchers.IO) {
            val archive = ResourceArchive.read(file, directory, command.expectedPublisher?.takeIf(String::isNotBlank))
            val voiceType = if (archive.manifest.resourceType == ResourceType.VOICE) {
                val payload = archive.file(requireNotNull(archive.content.payload))
                runCatching { ExternalFileTypes.inspect(payload, payload.name) }.getOrNull()?.takeIf { it.isVoice }
            } else null
            ResourceInstallPrompt(token, archive, voiceType = voiceType)
        }
        receipts[token] = ResourceReceipt(owner, "PENDING")
        while (receipts.size > 128) receipts.remove(receipts.keys.first())
        withContext(Dispatchers.Main) { mutable.value = prompt }
        status(owner, token)
    }
    private fun status(owner: String, token: String): AppReply {
        val receipt = receipts[token]?.takeIf { it.owner == owner } ?: return AppReply.Failure("NOT_FOUND", "导入记录不存在")
        return AppReply.Data(buildJsonObject { put("token", token); put("state", receipt.state); put("message", receipt.message) })
    }
    internal fun missingVoice(): ExternalFileType? = mutable.value?.voiceType?.let(model.externalFiles::resolveVoiceEngine)
        ?.takeUnless(model.externalFiles::engineReady)
    internal fun guide() {
        val prompt = mutable.value ?: return
        val engine = missingVoice()?.engineId ?: return
        model.openVoiceEngineStore(engine) { opened ->
            if (opened && mutable.value?.token == prompt.token) {
                receipts[prompt.token]?.let { receipts[prompt.token] = it.copy(state = "DEFERRED") }
                mutable.value = null
                discard(prompt)
            }
        }
    }
    internal fun dismiss() {
        if (mutable.value?.busy == true) { mutable.value = null; return }
        val prompt = mutable.value?.takeUnless { it.busy } ?: return
        receipts[prompt.token]?.let { receipts[prompt.token] = it.copy(state = "CANCELLED") }
        mutable.value = null; discard(prompt)
    }
    private fun discard(prompt: ResourceInstallPrompt) {
        scope.launch(Dispatchers.IO) { runCatching { prompt.archive.directory.deleteRecursively() } }
    }
    internal fun confirm() {
        val prompt = mutable.value?.takeUnless { it.busy } ?: return
        if (missingVoice() != null) { guide(); return }
        mutable.value = prompt.copy(busy = true, error = null)
        importing = scope.launch {
            try {
                importResource(model, prompt.archive)
                receipts[prompt.token]?.let { receipts[prompt.token] = it.copy(state = "COMPLETED") }
                withContext(Dispatchers.IO) { runCatching { prompt.archive.directory.deleteRecursively() } }
                if (mutable.value?.token == prompt.token) mutable.value = null
                model.message(model.hostCopy("resource.added", "name" to prompt.archive.manifest.name))
            } catch (cancel: CancellationException) { throw cancel }
            catch (e: Exception) {
                val message = model.hostCopy("resource.import_failed")
                receipts[prompt.token]?.let { receipts[prompt.token] = it.copy(state = "FAILED", message = message) }
                if (mutable.value?.token == prompt.token) mutable.value = prompt.copy(error = message)
                else { discard(prompt); model.message(message) }
            }
        }
    }
}
