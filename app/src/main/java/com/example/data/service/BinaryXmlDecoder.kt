package com.example.data.service

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin Android Binary XML (AXML) decoder for AndroidManifest.xml and compiled resource XMLs.
 */
object BinaryXmlDecoder {

    private const val CHUNK_AXML_FILE = 0x00080003
    private const val CHUNK_STRING_POOL = 0x001C0001
    private const val CHUNK_RESOURCE_IDS = 0x00080180
    private const val CHUNK_XML_START_NAMESPACE = 0x00100100
    private const val CHUNK_XML_END_NAMESPACE = 0x00100101
    private const val CHUNK_XML_START_TAG = 0x00100102
    private const val CHUNK_XML_END_TAG = 0x00100103
    private const val CHUNK_XML_TEXT = 0x00100104

    fun decode(bytes: ByteArray): String {
        if (bytes.size < 8) return String(bytes, Charsets.UTF_8)
        val trimmed = bytes.copyOfRange(0, minOf(32, bytes.size)).toString(Charsets.UTF_8).trimStart()
        if (trimmed.startsWith("<")) {
            return bytes.toString(Charsets.UTF_8)
        }

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val fileType = buf.getInt(0)
        if (fileType != CHUNK_AXML_FILE) {
            return "<!-- Unsupported binary XML header: 0x${fileType.toString(16)} -->"
        }

        var pos = 8
        var strings: List<String> = emptyList()
        val namespaces = mutableMapOf<String, String>()
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        var indent = 0
        var printedRootNs = false

        while (pos + 8 <= bytes.size) {
            val chunkType = buf.getInt(pos)
            val chunkSize = buf.getInt(pos + 4)
            if (chunkSize <= 0 || pos + chunkSize > bytes.size) break

            when (chunkType) {
                CHUNK_STRING_POOL -> {
                    strings = parseStringPool(bytes, pos)
                }
                CHUNK_RESOURCE_IDS -> {
                    // Resource ID map skipped cleanly
                }
                CHUNK_XML_START_NAMESPACE -> {
                    val prefixIdx = buf.getInt(pos + 16)
                    val uriIdx = buf.getInt(pos + 20)
                    val prefix = strings.getOrNull(prefixIdx).orEmpty()
                    val uri = strings.getOrNull(uriIdx).orEmpty()
                    if (uri.isNotEmpty() && prefix.isNotEmpty()) {
                        namespaces[uri] = prefix
                    }
                }
                CHUNK_XML_END_NAMESPACE -> Unit
                CHUNK_XML_START_TAG -> {
                    val nsIdx = buf.getInt(pos + 16)
                    val nameIdx = buf.getInt(pos + 20)
                    val attrStart = buf.getShort(pos + 24).toInt() and 0xFFFF
                    val attrSize = buf.getShort(pos + 26).toInt() and 0xFFFF
                    val attrCount = buf.getShort(pos + 28).toInt() and 0xFFFF

                    val tagName = qualifiedName(strings, namespaces, nsIdx, nameIdx)
                    sb.append("  ".repeat(indent)).append("<").append(tagName)

                    if (!printedRootNs && namespaces.isNotEmpty()) {
                        for ((uri, prefix) in namespaces) {
                            sb.append("\n").append("  ".repeat(indent + 1))
                                .append("xmlns:").append(prefix).append("=\"").append(escapeXml(uri)).append("\"")
                        }
                        printedRootNs = true
                    }

                    val attrsBase = pos + 16 + attrStart
                    val step = if (attrSize >= 20) attrSize else 20
                    for (i in 0 until attrCount) {
                        val aOff = attrsBase + i * step
                        if (aOff + 20 > pos + chunkSize) break
                        val aNsIdx = buf.getInt(aOff)
                        val aNameIdx = buf.getInt(aOff + 4)
                        val aRawValIdx = buf.getInt(aOff + 8)
                        val aValType = (buf.getInt(aOff + 12) ushr 24) and 0xFF
                        val aValData = buf.getInt(aOff + 16)

                        val attrName = qualifiedName(strings, namespaces, aNsIdx, aNameIdx)
                        val attrVal = formatAttrValue(strings, aRawValIdx, aValType, aValData)
                        sb.append("\n").append("  ".repeat(indent + 1))
                            .append(attrName).append("=\"").append(escapeXml(attrVal)).append("\"")
                    }
                    sb.append(">\n")
                    indent++
                }
                CHUNK_XML_END_TAG -> {
                    indent = (indent - 1).coerceAtLeast(0)
                    val nsIdx = buf.getInt(pos + 16)
                    val nameIdx = buf.getInt(pos + 20)
                    val tagName = qualifiedName(strings, namespaces, nsIdx, nameIdx)
                    sb.append("  ".repeat(indent)).append("</").append(tagName).append(">\n")
                }
                CHUNK_XML_TEXT -> {
                    val textIdx = buf.getInt(pos + 16)
                    val text = strings.getOrNull(textIdx)?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        sb.append("  ".repeat(indent)).append(escapeXml(text)).append("\n")
                    }
                }
            }
            pos += chunkSize
        }
        return sb.toString()
    }

    private fun parseStringPool(bytes: ByteArray, pos: Int): List<String> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val stringCount = buf.getInt(pos + 8)
        val flags = buf.getInt(pos + 16)
        val stringsStart = buf.getInt(pos + 20)
        val isUtf8 = (flags and (1 shl 8)) != 0
        val offsetsStart = pos + 28
        val dataStart = pos + stringsStart
        val result = ArrayList<String>(stringCount.coerceAtMost(20000))

        for (i in 0 until stringCount) {
            val offsetPos = offsetsStart + i * 4
            if (offsetPos + 4 > bytes.size) break
            val relOffset = buf.getInt(offsetPos)
            var strPos = dataStart + relOffset
            if (strPos < 0 || strPos >= bytes.size) {
                result.add("")
                continue
            }
            if (isUtf8) {
                // Skip UTF-16 length (1 or 2 bytes)
                val u16 = bytes[strPos].toInt() and 0xFF
                strPos += if ((u16 and 0x80) != 0) 2 else 1
                if (strPos >= bytes.size) {
                    result.add("")
                    continue
                }
                val u8First = bytes[strPos].toInt() and 0xFF
                val byteLen = if ((u8First and 0x80) != 0 && strPos + 1 < bytes.size) {
                    val len = ((u8First and 0x7F) shl 8) or (bytes[strPos + 1].toInt() and 0xFF)
                    strPos += 2
                    len
                } else {
                    strPos += 1
                    u8First
                }
                val end = (strPos + byteLen).coerceAtMost(bytes.size)
                result.add(String(bytes, strPos, (end - strPos).coerceAtLeast(0), Charsets.UTF_8))
            } else {
                if (strPos + 2 > bytes.size) {
                    result.add("")
                    continue
                }
                val first = buf.getShort(strPos).toInt() and 0xFFFF
                val charLen = if ((first and 0x8000) != 0 && strPos + 4 <= bytes.size) {
                    val len = ((first and 0x7FFF) shl 16) or (buf.getShort(strPos + 2).toInt() and 0xFFFF)
                    strPos += 4
                    len
                } else {
                    strPos += 2
                    first
                }
                val byteLen = (charLen * 2).coerceAtMost((bytes.size - strPos).coerceAtLeast(0))
                result.add(String(bytes, strPos, byteLen, Charsets.UTF_16LE))
            }
        }
        return result
    }

    private fun qualifiedName(
        strings: List<String>,
        namespaces: Map<String, String>,
        nsIdx: Int,
        nameIdx: Int
    ): String {
        val name = strings.getOrNull(nameIdx).orEmpty().ifEmpty { "tag" }
        if (nsIdx < 0) return name
        val uri = strings.getOrNull(nsIdx) ?: return name
        val prefix = namespaces[uri]
        return if (!prefix.isNullOrEmpty()) "$prefix:$name" else name
    }

    private fun formatAttrValue(
        strings: List<String>,
        rawStrIdx: Int,
        type: Int,
        data: Int
    ): String {
        if (rawStrIdx >= 0 && rawStrIdx < strings.size) {
            return strings[rawStrIdx]
        }
        return when (type) {
            0x01 -> "@0x${Integer.toHexString(data)}" // Reference
            0x03 -> strings.getOrNull(data) ?: ""
            0x10 -> data.toString()
            0x11 -> "0x${Integer.toHexString(data)}"
            0x12 -> if (data != 0) "true" else "false"
            else -> "0x${Integer.toHexString(data)}"
        }
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
}
