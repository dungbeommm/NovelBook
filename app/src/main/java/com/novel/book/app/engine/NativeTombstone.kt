@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.novel.book.app.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber

// Fields used from AOSP debuggerd/proto/tombstone.proto. Unused fields stay out of the report.
@Serializable
private data class Tombstone(
    @ProtoNumber(6) val tid: Int = 0,
    @ProtoNumber(10) val signal: TombstoneSignal? = null,
    @ProtoNumber(14) val abortMessage: String = "",
    @ProtoNumber(15) val causes: List<TombstoneCause> = emptyList(),
    @ProtoNumber(16) val threads: Map<Int, TombstoneThread> = emptyMap(),
)

@Serializable
private data class TombstoneSignal(
    @ProtoNumber(1) val number: Int = 0,
    @ProtoNumber(2) val name: String = "",
    @ProtoNumber(3) val code: Int = 0,
    @ProtoNumber(4) val codeName: String = "",
)

@Serializable
private data class TombstoneCause(@ProtoNumber(1) val description: String = "")

@Serializable
private data class TombstoneThread(
    @ProtoNumber(1) val id: Int = 0,
    @ProtoNumber(2) val name: String = "",
    @ProtoNumber(4) val backtrace: List<TombstoneFrame> = emptyList(),
)

@Serializable
private data class TombstoneFrame(
    @ProtoNumber(1) val relativePc: Long = 0,
    @ProtoNumber(4) val function: String = "",
    @ProtoNumber(5) val functionOffset: Long = 0,
    @ProtoNumber(6) val file: String = "",
    @ProtoNumber(8) val buildId: String = "",
)

internal fun formatNativeTombstone(bytes: ByteArray): String {
    val tombstone = ProtoBuf.decodeFromByteArray<Tombstone>(bytes)
    val thread = tombstone.threads[tombstone.tid] ?: tombstone.threads.values.firstOrNull { it.id == tombstone.tid }
    return buildString {
        tombstone.signal?.let { signal ->
            appendLine("Tín hiệu: ${signal.name.ifBlank { "Signal" }} (${signal.number}), mã ${signal.code} ${signal.codeName}".trimEnd())
        }
        if (tombstone.abortMessage.isNotBlank()) {
            appendLine("Thông báo abort: ${tombstone.abortMessage.take(4096)}")
        }
        tombstone.causes.take(8).forEach { cause ->
            if (cause.description.isNotBlank()) appendLine("Nguyên nhân: ${cause.description.take(1024)}")
        }
        if (thread != null) {
            appendLine("Luồng gặp sự cố: ${thread.name.ifBlank { "Không rõ tên" }} (TID ${tombstone.tid})")
            if (thread.backtrace.isNotEmpty()) appendLine("Backtrace:")
            thread.backtrace.take(80).forEachIndexed { index, frame ->
                val address = java.lang.Long.toUnsignedString(frame.relativePc, 16).padStart(8, '0')
                val symbol = frame.function.takeIf { it.isNotBlank() }?.let {
                    " (${it.take(256)}+${frame.functionOffset})"
                }.orEmpty()
                val build = frame.buildId.takeIf { it.isNotBlank() }?.let { " (BuildId: ${it.take(128)})" }.orEmpty()
                appendLine("#${index.toString().padStart(2, '0')} pc $address ${frame.file.take(512)}$symbol$build")
            }
            if (thread.backtrace.size > 80) appendLine("… Chỉ hiển thị 80 khung đầu.")
        }
    }.trim()
}
