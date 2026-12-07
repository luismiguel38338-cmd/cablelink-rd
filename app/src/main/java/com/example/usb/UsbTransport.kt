package com.example.usb

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Canal de flujo bidireccional sobre USB (Host o Accesorio).
 */
interface UsbTransport : Closeable {
    val inputStream: InputStream
    val outputStream: OutputStream
    val modeDescription: String
    val isOpen: Boolean
}

/**
 * Transporte en modo Accesorio USB (AOA) mediante ParcelFileDescriptor del sistema.
 */
class UsbAccessoryTransport(
    private val pfd: ParcelFileDescriptor
) : UsbTransport {
    private val closed = AtomicBoolean(false)
    override val inputStream: InputStream = FileInputStream(pfd.fileDescriptor)
    override val outputStream: OutputStream = FileOutputStream(pfd.fileDescriptor)
    override val modeDescription: String = "Accesorio USB (AOA)"
    override val isOpen: Boolean get() = !closed.get()

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            runCatching { inputStream.close() }
            runCatching { outputStream.close() }
            runCatching { pfd.close() }
        }
    }
}

/**
 * Transporte en modo Host USB usando transferencias Bulk IN/OUT hacia el otro teléfono.
 *
 * IMPORTANTE: bulkTransfer(..., timeout) devuelve -1 cuando no hay datos en el intervalo
 * de espera (timeout normal de inactividad), NO necesariamente por desconexión del cable.
 * Por ello verificamos isDeviceStillPresent() antes de lanzar IOException para evitar que
 * el enlace se caiga segundos después de conectar.
 */
class UsbHostTransport(
    private val connection: UsbDeviceConnection,
    private val usbInterface: UsbInterface,
    private val inEndpoint: UsbEndpoint,
    private val outEndpoint: UsbEndpoint,
    private val isDeviceStillPresent: () -> Boolean
) : UsbTransport {

    private val closed = AtomicBoolean(false)
    override val modeDescription: String = "Host USB (Bulk OTG)"
    override val isOpen: Boolean get() = !closed.get()

    override val inputStream: InputStream = object : InputStream() {
        private var currentBuffer = ByteArray(0)
        private var position = 0
        private val readScratch = ByteArray(16 * 1024)

        override fun read(): Int {
            val single = ByteArray(1)
            val count = read(single, 0, 1)
            return if (count <= 0) -1 else single[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            while (position >= currentBuffer.size) {
                if (closed.get()) return -1
                val transferred = connection.bulkTransfer(inEndpoint, readScratch, readScratch.size, 1000)
                if (transferred > 0) {
                    currentBuffer = readScratch.copyOf(transferred)
                    position = 0
                    break
                }
                if (closed.get()) return -1
                // transferred <= 0 puede ser timeout de espera en reposo; comprobar si el cable sigue presente
                if (!isDeviceStillPresent()) {
                    throw IOException("El dispositivo USB se desconectó físicamente")
                }
                try {
                    Thread.sleep(15)
                } catch (_: InterruptedException) {
                    return -1
                }
            }
            val toCopy = minOf(len, currentBuffer.size - position)
            System.arraycopy(currentBuffer, position, b, off, toCopy)
            position += toCopy
            return toCopy
        }
    }

    override val outputStream: OutputStream = object : OutputStream() {
        override fun write(b: Int) {
            write(byteArrayOf(b.toByte()), 0, 1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            var remaining = len
            var currentOffset = off
            while (remaining > 0) {
                if (closed.get()) throw IOException("Transporte USB cerrado")
                val chunk = minOf(remaining, 16 * 1024)
                val slice = b.copyOfRange(currentOffset, currentOffset + chunk)
                val sent = connection.bulkTransfer(outEndpoint, slice, slice.size, 5000)
                if (sent < 0) {
                    if (!isDeviceStillPresent()) {
                        throw IOException("Cable USB desconectado al enviar datos")
                    }
                    throw IOException("Tiempo de espera agotado al escribir datos por USB")
                }
                currentOffset += sent
                remaining -= sent
            }
        }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) {
            runCatching { connection.releaseInterface(usbInterface) }
            runCatching { connection.close() }
        }
    }
}

/**
 * Implementación estándar del protocolo Android Open Accessory (AOA)
 * para negociar enlace de datos entre un teléfono Host y un teléfono Android destino.
 */
object AoaHandshake {
    private const val GOOGLE_VID = 0x18D1
    private val AOA_PIDS = setOf(0x2D00, 0x2D01, 0x2D04, 0x2D05)

    fun isAoaDevice(device: UsbDevice): Boolean =
        device.vendorId == GOOGLE_VID && device.productId in AOA_PIDS

    /**
     * Envía las transferencias de control AOA v1 para poner el teléfono conectado en modo Accesorio.
     * Devuelve true si el dispositivo aceptó cambiar a modo Accesorio.
     */
    fun initiateAccessoryMode(connection: UsbDeviceConnection): Boolean {
        val protocolBuffer = ByteArray(2)
        val versionResult = connection.controlTransfer(
            0xC0, // USB_DIR_IN | USB_TYPE_VENDOR
            51,   // ACCESSORY_GET_PROTOCOL
            0,
            0,
            protocolBuffer,
            protocolBuffer.size,
            1500
        )
        if (versionResult < 0) return false
        val aoaVersion = (protocolBuffer[1].toInt() and 0xFF shl 8) or (protocolBuffer[0].toInt() and 0xFF)
        if (aoaVersion < 1) return false

        fun sendString(index: Int, value: String) {
            val bytes = (value + "\u0000").toByteArray(Charsets.UTF_8)
            connection.controlTransfer(0x40, 52, 0, index, bytes, bytes.size, 1000)
        }

        sendString(0, "LM Produce")
        sendString(1, "CableLink RD")
        sendString(2, "Puente directo USB entre teléfonos")
        sendString(3, "1.0")
        sendString(4, "https://lmproduce.com/cablelink")
        sendString(5, "CBL-RD-001")

        val startResult = connection.controlTransfer(0x40, 53, 0, 0, null, 0, 1500)
        return startResult >= 0
    }
}
