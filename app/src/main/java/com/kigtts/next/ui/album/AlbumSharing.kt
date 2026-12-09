package com.kigtts.next.ui.album

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.kigtts.next.i18n.uiCopy
import com.kigtts.next.media.AlbumMedia
import com.kigtts.next.media.needsPixelOrientation
import com.kigtts.next.media.orientJpegForTransfer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

@Composable
internal fun rememberAlbumMediaShare(message: (String) -> Unit): (List<AlbumMedia>) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report = rememberUpdatedState(message)
    var sharing by remember { mutableStateOf(false) }
    return remember(context, scope) { { photos ->
        if (photos.isNotEmpty() && !sharing) {
            sharing = true
            scope.launch {
                try {
                    val uris = prepareAlbumShare(context, photos)
                    val multiple = uris.size > 1
                    val intent = Intent(if (multiple) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
                        type = if (multiple) {
                            if (photos.all { !it.video }) "image/*" else if (photos.all { it.video }) "video/*" else "*/*"
                        } else context.contentResolver.getType(uris.first()) ?: photos.first().mime
                        if (multiple) putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                        else putExtra(Intent.EXTRA_STREAM, uris.first())
                        clipData = ClipData.newUri(context.contentResolver, context.uiCopy("action.share"), uris.first()).apply {
                            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                        }
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { report.value(context.uiCopy("album.share_failed")) }
                catch (_: OutOfMemoryError) { report.value(context.uiCopy("album.share_failed")) }
                finally { sharing = false }
            }
        }
    } }
}

private suspend fun prepareAlbumShare(context: Context, photos: List<AlbumMedia>): List<Uri> = withContext(Dispatchers.IO) {
    val directory = File(context.cacheDir, "cards/album-share")
    val expiration = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
    directory.listFiles().orEmpty().filter { it.isFile && it.lastModified() < expiration }.forEach(File::delete)
    val prepared = mutableListOf<File>()
    try {
        photos.map { photo ->
            ensureActive()
            if (!photo.mime.equals("image/jpeg", true) && !photo.mime.equals("image/jpg", true)) return@map photo.uri
            val resolver = context.contentResolver
            val rotated = runCatching {
                resolver.openInputStream(photo.uri)?.use { stream -> ExifInterface(stream).needsPixelOrientation } == true
            }.getOrDefault(false)
            if (!rotated) return@map photo.uri
            check(directory.isDirectory || directory.mkdirs())
            val original = File.createTempFile("incoming-", ".jpg", directory)
            try {
                requireNotNull(resolver.openInputStream(photo.uri)).use { input ->
                    original.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var bytes = 0L
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            bytes += count
                            require(bytes <= 320L * 1024 * 1024)
                            output.write(buffer, 0, count)
                        }
                    }
                }
                val file = orientJpegForTransfer(original, directory) ?: return@map photo.uri
                prepared += file
                FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            } finally { original.delete() }
        }
    } catch (failure: Throwable) {
        prepared.forEach(File::delete)
        throw failure
    }
}
