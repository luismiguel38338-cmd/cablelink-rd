package com.example.usb

import com.example.model.DeviceRole
import com.example.model.ScreenQuality
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32

/**
 * Protocolo binario de bloques con verificación para el enlace directo USB de CABLELINK RD.
 *
 * Estructura de trama:
 * [4B Magic "CBL1"] [1B Version] [1B PacketType] [4B PayloadLength] [PayloadLength B] [4B CRC32]
 */
object CableProtocol {
    val MAGIC = byteArrayOf('C'.code.toByte(), 'B'.code.toByte(), 'L'.code.toByte(), '1'.code.toByte())
    const val VERSION: Byte = 1
    const val MAX_FRAME_SIZE = 4 * 1024 * 1024 // 4 MB máx. por trama para proteger memoria
    const val CHUNK_SIZE_BYTES = 64 * 1024 // Bloques de 64 KB para máxima velocidad y respuesta

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    enum class PacketType(val code: Byte) {
        HELLO(1),
        ROLE_SYNC(2),
        FILE_META(3),
        FILE_CHUNK(4),
        FILE_ACK(5),
        TRANSFER_CONTROL(6),
        SCREEN_CONFIG(7),
        SCREEN_FRAME(8),
        PING(9),
        PONG(10),
        CLIPBOARD_SYNC(11),
        SYNC_INDEX_REQUEST(12),
        SYNC_INDEX_RESPONSE(13),
        SPEED_TEST_DATA(14),
        SPEED_TEST_ACK(15),
        REMOTE_COMMAND(16),
        REMOTE_COMMAND_ACK(17),
        REMOTE_TELEMETRY(18),
        QUICK_NOTE(19),
        PAIR_AUTH_REQUEST(20),
        PAIR_AUTH_RESPONSE(21);

        companion object {
            fun fromCode(code: Byte): PacketType? = entries.firstOrNull { it.code == code }
        }
    }

    @Serializable
    data class HelloPayload(
        val deviceModel: String,
        val role: DeviceRole,
        val protocolVersion: Int = 1,
        val supportsAvc: Boolean = true
    )

    @Serializable
    data class RolePayload(
        val role: DeviceRole
    )

    @Serializable
    data class FileMetaPayload(
        val fileId: String,
        val fileName: String,
        val categoryName: String,
        val relativeSubPath: String,
        val mimeType: String,
        val totalBytes: Long,
        val sha256: String,
        val isApk: Boolean = false,
        val resumeOffset: Long = 0L
    )

    @Serializable
    data class FileAckPayload(
        val fileId: String,
        val receivedBytes: Long,
        val verified: Boolean,
        val errorMessage: String? = null
    )

    @Serializable
    enum class ControlAction {
        PAUSE,
        RESUME,
        CANCEL,
        SESSION_START,
        SESSION_COMPLETE
    }

    @Serializable
    data class ControlPayload(
        val action: ControlAction,
        val totalFiles: Int = 0,
        val totalBytes: Long = 0L
    )

    @Serializable
    data class ScreenConfigPayload(
        val active: Boolean,
        val width: Int,
        val height: Int,
        val qualityName: String,
        val codecMime: String = "video/avc"
    )

    @Serializable
    data class ClipboardPayload(
        val text: String,
        val timestampMillis: Long
    )

    @Serializable
    data class SyncIndexItem(
        val fileName: String,
        val sizeBytes: Long
    )

    @Serializable
    data class SyncIndexPayload(
        val items: List<SyncIndexItem>
    )

    @Serializable
    data class SpeedTestAckPayload(
        val sequenceId: Int,
        val bytesReceived: Int
    )

    @Serializable
    data class RemoteCommandPayload(
        val commandId: String,
        val command: com.example.model.RemoteCommandType,
        val argument: String = "",
        val sentAtMillis: Long
    )

    @Serializable
    data class RemoteTelemetryPayload(
        val deviceModel: String,
        val batteryPercent: Int,
        val isCharging: Boolean,
        val batteryTempC: Float,
        val freeStorageBytes: Long,
        val totalStorageBytes: Long,
        val mediaVolumePercent: Int,
        val torchOn: Boolean,
        val updatedAtMillis: Long
    )

    @Serializable
    data class RemoteCommandAckPayload(
        val commandId: String,
        val command: com.example.model.RemoteCommandType,
        val executed: Boolean,
        val message: String,
        val telemetry: RemoteTelemetryPayload? = null
    )

    @Serializable
    data class QuickNotePayload(
        val id: String,
        val text: String,
        val senderModel: String,
        val sentAtMillis: Long
    )

    @Serializable
    data class PairAuthRequestPayload(
        val requestId: String,
        val deviceModel: String,
        val pairingCode: String,
        val transportKind: String,
        val requestFiles: Boolean = true,
        val requestScreen: Boolean = true,
        val requestRemote: Boolean = true
    )

    @Serializable
    data class PairAuthResponsePayload(
        val requestId: String,
        val approved: Boolean,
        val deviceModel: String,
        val grantedFiles: Boolean = true,
        val grantedScreen: Boolean = true,
        val grantedRemote: Boolean = true,
        val reason: String = ""
    )

    data class Packet(
        val type: PacketType,
        val payload: ByteArray
    )

    /**
     * Serializa y escribe una trama completa con CRC32 en el flujo de salida USB.
     */
    fun writePacket(output: OutputStream, type: PacketType, payload: ByteArray) {
        require(payload.size <= MAX_FRAME_SIZE) { "Trama excede el tamaño máximo permitido" }
        val crc = CRC32().apply {
            update(type.code.toInt())
            update(payload)
        }.value.toInt()

        val header = ByteBuffer.allocate(10).order(ByteOrder.BIG_ENDIAN).apply {
            put(MAGIC)
            put(VERSION)
            put(type.code)
            putInt(payload.size)
        }.array()

        val footer = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(crc).array()

        synchronized(output) {
            output.write(header)
            if (payload.isNotEmpty()) {
                output.write(payload)
            }
            output.write(footer)
            output.flush()
        }
    }

    /**
     * Lee y valida una trama completa desde el flujo de entrada USB.
     */
    fun readPacket(input: InputStream): Packet {
        val dataIn = DataInputStream(input)
        val header = ByteArray(10)
        dataIn.readFully(header)

        for (i in MAGIC.indices) {
            if (header[i] != MAGIC[i]) {
                throw IllegalStateException("Cabecera USB inválida: no coincide con protocolo CBL1")
            }
        }
        val version = header[4]
        if (version != VERSION) {
            throw IllegalStateException("Versión de protocolo no compatible: $version")
        }
        val type = PacketType.fromCode(header[5])
            ?: throw IllegalStateException("Tipo de paquete desconocido: ${header[5]}")
        val length = ByteBuffer.wrap(header, 6, 4).order(ByteOrder.BIG_ENDIAN).int
        if (length < 0 || length > MAX_FRAME_SIZE) {
            throw IllegalStateException("Longitud de trama fuera de rango: $length")
        }

        val payload = ByteArray(length)
        if (length > 0) {
            dataIn.readFully(payload)
        }

        val expectedCrc = dataIn.readInt()
        val actualCrc = CRC32().apply {
            update(type.code.toInt())
            update(payload)
        }.value.toInt()

        if (expectedCrc != actualCrc) {
            throw IllegalStateException("Error de integridad CRC32 en trama USB")
        }

        return Packet(type, payload)
    }

    /**
     * Construye el payload binario de un bloque de archivo (FILE_CHUNK).
     */
    fun encodeFileChunk(fileId: String, offset: Long, data: ByteArray, length: Int): ByteArray {
        val idBytes = fileId.toByteArray(Charsets.UTF_8)
        val buffer = ByteBuffer.allocate(2 + idBytes.size + 8 + length).order(ByteOrder.BIG_ENDIAN)
        buffer.putShort(idBytes.size.toShort())
        buffer.put(idBytes)
        buffer.putLong(offset)
        buffer.put(data, 0, length)
        return buffer.array()
    }

    data class DecodedFileChunk(
        val fileId: String,
        val offset: Long,
        val data: ByteArray
    )

    /**
     * Decodifica un payload binario de FILE_CHUNK.
     */
    fun decodeFileChunk(payload: ByteArray): DecodedFileChunk {
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        val idLen = buffer.short.toInt() and 0xFFFF
        val idBytes = ByteArray(idLen)
        buffer.get(idBytes)
        val offset = buffer.long
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        return DecodedFileChunk(
            fileId = String(idBytes, Charsets.UTF_8),
            offset = offset,
            data = data
        )
    }

    /**
     * Codifica un paquete de video H.264 para compartir pantalla por USB.
     */
    fun encodeScreenFrame(flags: Int, ptsUs: Long, frameData: ByteArray): ByteArray {
        val buffer = ByteBuffer.allocate(1 + 8 + frameData.size).order(ByteOrder.BIG_ENDIAN)
        buffer.put(flags.toByte())
        buffer.putLong(ptsUs)
        buffer.put(frameData)
        return buffer.array()
    }

    data class DecodedScreenFrame(
        val flags: Int,
        val ptsUs: Long,
        val data: ByteArray
    )

    fun decodeScreenFrame(payload: ByteArray): DecodedScreenFrame {
        val buffer = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
        val flags = buffer.get().toInt()
        val ptsUs = buffer.long
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        return DecodedScreenFrame(flags, ptsUs, data)
    }

    inline fun <reified T> encodeJson(value: T): ByteArray =
        json.encodeToString(value).toByteArray(Charsets.UTF_8)

    inline fun <reified T> decodeJson(bytes: ByteArray): T =
        json.decodeFromString(String(bytes, Charsets.UTF_8))

    /**
     * Calcula la suma SHA-256 de un flujo de entrada sin cargarlo completo en RAM.
     */
    fun computeSha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
