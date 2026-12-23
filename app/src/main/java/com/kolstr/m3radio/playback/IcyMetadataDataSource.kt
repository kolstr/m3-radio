package com.kolstr.m3radio.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.util.TreeMap

/**
 * Splits interleaved ICY metadata out of an upstream data source before ExoPlayer sees it.
 * The raw metadata blocks are delivered through [onMetadata] as soon as they are read, instead of
 * waiting for ExoPlayer's metadata track to reach the current playback position.
 */
@OptIn(UnstableApi::class)
internal class IcyMetadataDataSource(
    private val upstream: DataSource,
    private val onMetadata: (Uri, ByteArray) -> Unit,
) : DataSource {
    private var splitter: IcyStreamSplitter? = null
    private var exposedHeaders: Map<String, List<String>> = emptyMap()

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        splitter = null
        exposedHeaders = emptyMap()

        val length = upstream.open(dataSpec)
        val headers = upstream.getResponseHeaders()
        val interval = icyMetadataInterval(headers)
        if (interval != null) {
            val sourceUri = dataSpec.uri
            // Hide icy-metaint so Media3 does not wrap this source in its own IcyDataSource.
            exposedHeaders = withoutIcyMetaint(headers)
            splitter = IcyStreamSplitter(
                metadataInterval = interval,
                readUpstream = { buffer, offset, length -> upstream.read(buffer, offset, length) },
                onMetadata = { metadata -> onMetadata(sourceUri, metadata) },
            )
        } else {
            exposedHeaders = headers
        }
        return length
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        splitter?.read(buffer, offset, length) ?: upstream.read(buffer, offset, length)

    override fun getUri(): Uri? = upstream.getUri()

    override fun getResponseHeaders(): Map<String, List<String>> = exposedHeaders

    override fun close() {
        upstream.close()
    }

    @OptIn(UnstableApi::class)
    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val onMetadata: (Uri, ByteArray) -> Unit,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource =
            IcyMetadataDataSource(upstreamFactory.createDataSource(), onMetadata)
    }
}

@OptIn(UnstableApi::class)
internal class IcyStreamSplitter(
    private val metadataInterval: Int,
    private val readUpstream: (ByteArray, Int, Int) -> Int,
    private val onMetadata: (ByteArray) -> Unit,
) {
    private var bytesUntilMetadata = metadataInterval

    fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesUntilMetadata == 0) {
            if (!readMetadataBlock()) return C.RESULT_END_OF_INPUT
            bytesUntilMetadata = metadataInterval
        }

        val bytesRead = readUpstream(buffer, offset, minOf(bytesUntilMetadata, length))
        if (bytesRead != C.RESULT_END_OF_INPUT) {
            bytesUntilMetadata -= bytesRead
        }
        return bytesRead
    }

    private fun readMetadataBlock(): Boolean {
        val lengthByte = ByteArray(1)
        if (!readFully(lengthByte, 0, 1)) return false
        val metadataLength = (lengthByte[0].toInt() and 0xFF) * 16
        if (metadataLength == 0) return true

        val metadata = ByteArray(metadataLength)
        if (!readFully(metadata, 0, metadataLength)) return false

        var end = metadataLength
        while (end > 0 && metadata[end - 1] == 0.toByte()) end--
        if (end > 0) {
            onMetadata(if (end == metadataLength) metadata else metadata.copyOf(end))
        }
        return true
    }

    private fun readFully(target: ByteArray, offset: Int, length: Int): Boolean {
        var total = 0
        while (total < length) {
            val read = readUpstream(target, offset + total, length - total)
            if (read <= 0) return false
            total += read
        }
        return true
    }
}

internal fun icyMetadataInterval(headers: Map<String, List<String>>): Int? =
    headers.entries
        .firstOrNull { it.key.equals(ICY_METAINT_HEADER, ignoreCase = true) }
        ?.value
        ?.firstOrNull()
        ?.trim()
        ?.toIntOrNull()
        ?.takeIf { it > 0 }

internal fun withoutIcyMetaint(headers: Map<String, List<String>>): Map<String, List<String>> =
    TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER).apply {
        headers.forEach { (key, values) ->
            if (!key.equals(ICY_METAINT_HEADER, ignoreCase = true)) put(key, values)
        }
    }

private const val ICY_METAINT_HEADER = "icy-metaint"
