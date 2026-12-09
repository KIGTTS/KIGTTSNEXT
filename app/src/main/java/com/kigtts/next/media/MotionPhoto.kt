package com.kigtts.next.media

import android.content.res.AssetFileDescriptor
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import org.xmlpull.v1.XmlPullParser

/** Google Motion Photo container and legacy MicroVideo. Verify a real ISO-BMFF clip before treating a still as live. */
object MotionPhoto {
    data class Clip(val offset: Long, val length: Long)
    fun locate(file: File): Clip? = runCatching {
        val head = file.inputStream().use { input ->
            val bytes=ByteArray(minOf(file.length(),4L*1024*1024).toInt()); var offset=0
            while(offset<bytes.size) { val read=input.read(bytes,offset,bytes.size-offset); if(read<0)break; offset+=read }; String(bytes,0,offset,Charsets.ISO_8859_1)
        }
        val size = videoLength(head) ?: return@runCatching null
        FileInputStream(file).use { clip(it.channel, 0, file.length(), size) }
    }.getOrNull()

    /** Scan JPEG metadata only. Grid cells never decode or copy the embedded video. */
    internal fun locate(asset: AssetFileDescriptor): Clip? = runCatching {
        val length = asset.length
        if (length < 16) return@runCatching null
        FileInputStream(asset.fileDescriptor).use { stream ->
            val channel = stream.channel
            val start = asset.startOffset
            val word = ByteBuffer.allocate(2)
            fun wordAt(position: Long): Int {
                if (position < 0 || position > length - 2) return -1
                word.clear()
                if (!channel.readFully(word, start + position)) return -1
                return word.getShort(0).toInt() and 0xffff
            }
            if (wordAt(0) != 0xffd8) return@use null
            var position = 2L
            while (position < minOf(length, 4L * 1024 * 1024)) {
                val marker = wordAt(position)
                if (marker == 0xffff) { position++; continue }
                if (marker !in 0xffc0..0xfffe || marker == 0xffda || marker == 0xffd9) break
                val size = wordAt(position + 2)
                if (size < 2 || position + 2 + size > length) break
                if (marker == 0xffe1) {
                    val segment = ByteBuffer.allocate(size - 2)
                    if (channel.readFully(segment, start + position + 4)) {
                        val videoSize = videoLength(segment.array().toString(Charsets.ISO_8859_1))
                        if (videoSize != null) clip(channel, start, length, videoSize)?.let { return@use it }
                    }
                }
                position += 2 + size
            }
            null
        }
    }.getOrNull()

    private fun videoLength(head: String): Long? {
        val begin=head.indexOf("<x:xmpmeta"); val end=head.indexOf("</x:xmpmeta>",begin)
        if(begin<0 || end<begin) return null
        val xml=head.substring(begin,end+12)
        if(xml.contains("<!DOCTYPE",ignoreCase=true)||xml.contains("<!ENTITY",ignoreCase=true))return null
        val parser=android.util.Xml.newPullParser().apply { setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);setInput(StringReader(xml)) }
        var modern: Long?=null; var legacy: Long?=null; var motion: Int?=null
        val camera="http://ns.google.com/photos/1.0/camera/";val item="http://ns.google.com/photos/1.0/container/item/"
        while(parser.eventType!=XmlPullParser.END_DOCUMENT) {
            if(parser.eventType==XmlPullParser.START_TAG) {
                var semantic="";var length:Long?=null
                for(a in 0 until parser.attributeCount) {
                    val name=parser.getAttributeName(a);val namespace=parser.getAttributeNamespace(a);val value=parser.getAttributeValue(a)
                    if(namespace==camera) when(name) { "MotionPhoto" -> motion=value.toIntOrNull();"MicroVideoOffset" -> legacy=value.toLongOrNull() }
                    if(namespace==item) when(name) { "Semantic" -> semantic=value;"Length" -> length=value.toLongOrNull() }
                }
                if(semantic=="MotionPhoto")modern=length
                if(parser.namespace==camera&&parser.name in setOf("MotionPhoto","MicroVideoOffset")) {
                    val name=parser.name;val value=parser.nextText().trim()
                    if(name=="MotionPhoto")motion=value.toIntOrNull() else legacy=value.toLongOrNull()
                }
            }
            parser.next()
        }
        return if (motion != null && motion != 1) null else modern ?: legacy
    }

    private fun clip(channel: FileChannel, start: Long, length: Long, size: Long): Clip? {
        if (size < 16 || size >= length) return null
        val offset = length - size
        val head = ByteBuffer.allocate(8)
        if (!channel.readFully(head, start + offset)) return null
        val box = head.getInt(0).toLong() and 0xffffffffL
        return Clip(offset, size).takeIf { head.getInt(4) == 0x66747970 && box in 8..size }
    }

    internal fun extract(asset: AssetFileDescriptor, clip: Clip, destination: File): Boolean {
        if (clip.length !in 16..256L * 1024 * 1024 || clip.offset != asset.length - clip.length) return false
        return FileInputStream(asset.fileDescriptor).use { source ->
            val channel = source.channel
            if (clip(channel, asset.startOffset, asset.length, clip.length) != clip) return@use false
            channel.position(asset.startOffset + clip.offset)
            destination.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var remaining = clip.length
                while (remaining > 0) {
                    val count = source.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                    if (count <= 0) return@use false
                    output.write(buffer, 0, count)
                    remaining -= count
                }
                true
            }
        }
    }
    fun extract(file: File, destination: File): Boolean {
        val clip=locate(file) ?: return false
        RandomAccessFile(file,"r").use { input -> input.seek(clip.offset); destination.outputStream().use { output ->
            val buffer=ByteArray(64*1024); var remaining=clip.length
            while(remaining>0) { val count=input.read(buffer,0,minOf(buffer.size.toLong(),remaining).toInt()); check(count>0); output.write(buffer,0,count);remaining-=count }
        } }; return true
    }
}

private fun FileChannel.readFully(target: ByteBuffer, offset: Long): Boolean {
    while (target.hasRemaining()) {
        if (read(target, offset + target.position()) <= 0) return false
    }
    return true
}

private const val MOTION_TIMESTAMP = "(?:MotionPhotoPresentationTimestampUs|MicroVideoPresentationTimestampUs)"
private val motionTimestampAttribute = Regex("""$MOTION_TIMESTAMP\s*=\s*["'](-?\d+)["']""")
private val motionTimestampElement = Regex("""<(?:[A-Za-z_][\w.-]*:)?$MOTION_TIMESTAMP(?:\s[^>]*)?>\s*(-?\d+)\s*</""")

internal fun motionPresentationTimestampUs(header: String): Long? =
    (motionTimestampAttribute.find(header) ?: motionTimestampElement.find(header))
        ?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it >= 0 }
