package com.example.usb

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Transporte de flujo bidireccional sobre red local Wi-Fi o Zona Wi-Fi (sin cable).
 * Reutiliza el mismo protocolo binario CBL1 con verificación CRC32 que el cable USB.
 */
class WifiSocketTransport(
    private val socket: Socket,
    override val modeDescription: String
) : UsbTransport {
    private val closed = AtomicBoolean(false)

    init {
        runCatching {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            socket.soTimeout = 0
        }
    }

    override val inputStream: InputStream = BufferedInputStream(socket.getInputStream(), 64 * 1024)
    override val outputStream: OutputStream = BufferedOutputStream(socket.getOutputStream(), 64 * 1024)
    override val isOpen: Boolean
        get() = !closed.get() && !socket.isClosed && socket.isConnected

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            runCatching { inputStream.close() }
            runCatching { outputStream.close() }
            runCatching { socket.close() }
        }
    }
}
