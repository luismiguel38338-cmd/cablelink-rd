package com.example

import com.example.model.DeviceRole
import com.example.model.formatBytes
import com.example.model.formatEta
import com.example.usb.CableProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/**
 * Pruebas unitarias del protocolo binario CBL1 y utilidades de formato.
 */
class CableProtocolTest {

    @Test
    fun `writePacket and readPacket roundtrip preserves payload and type`() {
        val out = ByteArrayOutputStream()
        val hello = CableProtocol.HelloPayload(
            deviceModel = "Samsung Galaxy A55",
            role = DeviceRole.SENDER,
            supportsAvc = true
        )
        val encoded = CableProtocol.encodeJson(hello)
        CableProtocol.writePacket(out, CableProtocol.PacketType.HELLO, encoded)

        val packet = CableProtocol.readPacket(ByteArrayInputStream(out.toByteArray()))
        assertEquals(CableProtocol.PacketType.HELLO, packet.type)
        val decoded = CableProtocol.decodeJson<CableProtocol.HelloPayload>(packet.payload)
        assertEquals("Samsung Galaxy A55", decoded.deviceModel)
        assertEquals(DeviceRole.SENDER, decoded.role)
    }

    @Test
    fun `readPacket rejects corrupted CRC32 bytes`() {
        val out = ByteArrayOutputStream()
        CableProtocol.writePacket(out, CableProtocol.PacketType.PING, byteArrayOf(1, 2, 3, 4))
        val raw = out.toByteArray()
        // Corromper último byte del CRC32
        raw[raw.size - 1] = (raw[raw.size - 1].toInt() xor 0xFF).toByte()

        assertThrows(IllegalStateException::class.java) {
            CableProtocol.readPacket(ByteArrayInputStream(raw))
        }
    }

    @Test
    fun `encodeFileChunk and decodeFileChunk preserve offset and data`() {
        val chunkBytes = "Bloque de prueba USB CableLink RD".toByteArray(Charsets.UTF_8)
        val packed = CableProtocol.encodeFileChunk("file-001", 65536L, chunkBytes, chunkBytes.size)
        val unpacked = CableProtocol.decodeFileChunk(packed)

        assertEquals("file-001", unpacked.fileId)
        assertEquals(65536L, unpacked.offset)
        assertArrayEquals(chunkBytes, unpacked.data)
    }

    @Test
    fun `encodeScreenFrame and decodeScreenFrame preserve H264 NAL payload`() {
        val nal = byteArrayOf(0x00, 0x00, 0x00, 0x01, 0x65, 0x88.toByte())
        val packed = CableProtocol.encodeScreenFrame(flags = 1, ptsUs = 123456789L, frameData = nal)
        val unpacked = CableProtocol.decodeScreenFrame(packed)

        assertEquals(1, unpacked.flags)
        assertEquals(123456789L, unpacked.ptsUs)
        assertArrayEquals(nal, unpacked.data)
    }

    @Test
    fun `computeSha256 matches known SHA256 digest`() {
        val input = ByteArrayInputStream("abc".toByteArray(Charsets.UTF_8))
        val sha = CableProtocol.computeSha256(input)
        assertEquals(64, sha.length)
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha
        )
    }

    @Test
    fun `formatBytes and formatEta format human readable Spanish strings`() {
        assertEquals("0 MB", formatBytes(0L))
        assertEquals("1.0 MB", formatBytes(1024L * 1024L))
        assertEquals("1.50 GB", formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("1 min 12 s", formatEta(72L))
        assertEquals("45 s", formatEta(45L))
    }
}
