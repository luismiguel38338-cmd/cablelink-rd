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

    @Test
    fun `tools protocol packets roundtrip cleanly`() {
        val out = ByteArrayOutputStream()
        val clip = CableProtocol.ClipboardPayload("https://lmproduce.com", 1730000000L)
        CableProtocol.writePacket(out, CableProtocol.PacketType.CLIPBOARD_SYNC, CableProtocol.encodeJson(clip))
        val pkt1 = CableProtocol.readPacket(ByteArrayInputStream(out.toByteArray()))
        assertEquals(CableProtocol.PacketType.CLIPBOARD_SYNC, pkt1.type)
        val decodedClip = CableProtocol.decodeJson<CableProtocol.ClipboardPayload>(pkt1.payload)
        assertEquals("https://lmproduce.com", decodedClip.text)

        val out2 = ByteArrayOutputStream()
        val syncPayload = CableProtocol.SyncIndexPayload(listOf(CableProtocol.SyncIndexItem("foto.jpg", 4096L)))
        CableProtocol.writePacket(out2, CableProtocol.PacketType.SYNC_INDEX_RESPONSE, CableProtocol.encodeJson(syncPayload))
        val pkt2 = CableProtocol.readPacket(ByteArrayInputStream(out2.toByteArray()))
        assertEquals(CableProtocol.PacketType.SYNC_INDEX_RESPONSE, pkt2.type)
        assertEquals(1, CableProtocol.decodeJson<CableProtocol.SyncIndexPayload>(pkt2.payload).items.size)
    }

    @Test
    fun `version comparator detects newer remote version tags accurately`() {
        org.junit.Assert.assertTrue(com.example.update.PlayUpdateManager.isNewerVersion("v1.1.0", "1.0"))
        org.junit.Assert.assertTrue(com.example.update.PlayUpdateManager.isNewerVersion("2.0", "1.9.9"))
        org.junit.Assert.assertFalse(com.example.update.PlayUpdateManager.isNewerVersion("v1.0", "1.0"))
        org.junit.Assert.assertFalse(com.example.update.PlayUpdateManager.isNewerVersion("0.9.5", "1.0"))
    }

    @Test
    fun `remote control, ack, telemetry, and quick note packets roundtrip cleanly`() {
        val out = ByteArrayOutputStream()
        val cmd = CableProtocol.RemoteCommandPayload(
            commandId = "cmd-42",
            command = com.example.model.RemoteCommandType.TOGGLE_TORCH,
            argument = "",
            sentAtMillis = 1730000100L
        )
        CableProtocol.writePacket(out, CableProtocol.PacketType.REMOTE_COMMAND, CableProtocol.encodeJson(cmd))
        val pktCmd = CableProtocol.readPacket(ByteArrayInputStream(out.toByteArray()))
        assertEquals(CableProtocol.PacketType.REMOTE_COMMAND, pktCmd.type)
        val decodedCmd = CableProtocol.decodeJson<CableProtocol.RemoteCommandPayload>(pktCmd.payload)
        assertEquals("cmd-42", decodedCmd.commandId)
        assertEquals(com.example.model.RemoteCommandType.TOGGLE_TORCH, decodedCmd.command)

        val ackOut = ByteArrayOutputStream()
        val telemetry = CableProtocol.RemoteTelemetryPayload(
            deviceModel = "Xiaomi 14",
            batteryPercent = 82,
            isCharging = true,
            batteryTempC = 31.5f,
            freeStorageBytes = 64_000_000_000L,
            totalStorageBytes = 128_000_000_000L,
            mediaVolumePercent = 60,
            torchOn = true,
            updatedAtMillis = 1730000200L
        )
        val ack = CableProtocol.RemoteCommandAckPayload(
            commandId = "cmd-42",
            command = com.example.model.RemoteCommandType.TOGGLE_TORCH,
            executed = true,
            message = "Linterna encendida",
            telemetry = telemetry
        )
        CableProtocol.writePacket(ackOut, CableProtocol.PacketType.REMOTE_COMMAND_ACK, CableProtocol.encodeJson(ack))
        val pktAck = CableProtocol.readPacket(ByteArrayInputStream(ackOut.toByteArray()))
        assertEquals(CableProtocol.PacketType.REMOTE_COMMAND_ACK, pktAck.type)
        val decodedAck = CableProtocol.decodeJson<CableProtocol.RemoteCommandAckPayload>(pktAck.payload)
        assertEquals(true, decodedAck.executed)
        assertEquals(82, decodedAck.telemetry?.batteryPercent)

        val noteOut = ByteArrayOutputStream()
        val note = CableProtocol.QuickNotePayload(
            id = "note-1",
            text = "Listo para transferir",
            senderModel = "Pixel 9",
            sentAtMillis = 1730000300L
        )
        CableProtocol.writePacket(noteOut, CableProtocol.PacketType.QUICK_NOTE, CableProtocol.encodeJson(note))
        val pktNote = CableProtocol.readPacket(ByteArrayInputStream(noteOut.toByteArray()))
        assertEquals(CableProtocol.PacketType.QUICK_NOTE, pktNote.type)
        assertEquals("Listo para transferir", CableProtocol.decodeJson<CableProtocol.QuickNotePayload>(pktNote.payload).text)
    }

    @Test
    fun `pair auth request and response roundtrip cleanly over WifiSocketTransport`() {
        val server = java.net.ServerSocket(0)
        val clientSocket = java.net.Socket("127.0.0.1", server.localPort)
        val acceptedSocket = server.accept()

        val clientTransport = com.example.usb.WifiSocketTransport(clientSocket, "Test Wi-Fi")
        val serverTransport = com.example.usb.WifiSocketTransport(acceptedSocket, "Test Wi-Fi")

        try {
            val req = CableProtocol.PairAuthRequestPayload(
                requestId = "auth-7",
                deviceModel = "Pixel 9",
                pairingCode = "4829",
                transportKind = "Wi-Fi Directo",
                requestFiles = true,
                requestScreen = false,
                requestRemote = true
            )
            CableProtocol.writePacket(
                clientTransport.outputStream,
                CableProtocol.PacketType.PAIR_AUTH_REQUEST,
                CableProtocol.encodeJson(req)
            )
            val receivedReqPkt = CableProtocol.readPacket(serverTransport.inputStream)
            assertEquals(CableProtocol.PacketType.PAIR_AUTH_REQUEST, receivedReqPkt.type)
            val decodedReq = CableProtocol.decodeJson<CableProtocol.PairAuthRequestPayload>(receivedReqPkt.payload)
            assertEquals("4829", decodedReq.pairingCode)
            assertEquals(false, decodedReq.requestScreen)

            val resp = CableProtocol.PairAuthResponsePayload(
                requestId = "auth-7",
                approved = true,
                deviceModel = "Samsung S24",
                grantedFiles = true,
                grantedScreen = false,
                grantedRemote = true,
                reason = "Autorizado"
            )
            CableProtocol.writePacket(
                serverTransport.outputStream,
                CableProtocol.PacketType.PAIR_AUTH_RESPONSE,
                CableProtocol.encodeJson(resp)
            )
            val receivedRespPkt = CableProtocol.readPacket(clientTransport.inputStream)
            assertEquals(CableProtocol.PacketType.PAIR_AUTH_RESPONSE, receivedRespPkt.type)
            val decodedResp = CableProtocol.decodeJson<CableProtocol.PairAuthResponsePayload>(receivedRespPkt.payload)
            assertEquals(true, decodedResp.approved)
            assertEquals("Samsung S24", decodedResp.deviceModel)
        } finally {
            clientTransport.close()
            serverTransport.close()
            server.close()
        }
    }
}
