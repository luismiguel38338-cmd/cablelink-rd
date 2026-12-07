package com.example.media

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import com.example.model.ScreenQuality
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Motor real de captura y decodificación H.264 (video/avc) con MediaProjection y MediaCodec.
 */
class ScreenCastEngine(private val context: Context) {

    private var encoder: MediaCodec? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var inputSurface: Surface? = null
    private var encoderThread: HandlerThread? = null
    private val isEncoding = AtomicBoolean(false)

    private var decoder: MediaCodec? = null
    private val isDecoding = AtomicBoolean(false)
    private val decoderLock = Any()

    /**
     * Comprueba si el hardware del teléfono dispone de códec AVC (H.264).
     */
    fun supportsAvcHardwareOrSoftware(): Boolean = runCatching {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        list.codecInfos.any { info ->
            info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }
        }
    }.getOrDefault(false)

    /**
     * Inicia la codificación en vivo desde MediaProjection enviando cada unidad NAL H.264 por el canal USB.
     */
    fun startSenderEncoding(
        projection: MediaProjection,
        quality: ScreenQuality,
        onEncodedFrame: (flags: Int, ptsUs: Long, data: ByteArray) -> Unit,
        onError: (String) -> Unit
    ) {
        stopSenderEncoding()
        if (!supportsAvcHardwareOrSoftware()) {
            onError("Este modelo no dispone de codificador H.264 compatible para transmitir pantalla.")
            return
        }

        runCatching {
            val densityDpi = context.resources.displayMetrics.densityDpi
            val format = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                quality.width,
                quality.height
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, quality.bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, quality.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = codec.createInputSurface()
            codec.start()

            val display = projection.createVirtualDisplay(
                "CableLinkScreenShare",
                quality.width,
                quality.height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null
            )

            encoder = codec
            inputSurface = surface
            virtualDisplay = display
            isEncoding.set(true)

            val thread = HandlerThread("CableLinkEncoder").apply { start() }
            encoderThread = thread
            Handler(thread.looper).post {
                val bufferInfo = MediaCodec.BufferInfo()
                while (isEncoding.get()) {
                    try {
                        val index = codec.dequeueOutputBuffer(bufferInfo, 20_000)
                        if (index >= 0) {
                            val outBuf: ByteBuffer? = codec.getOutputBuffer(index)
                            if (outBuf != null && bufferInfo.size > 0) {
                                val bytes = ByteArray(bufferInfo.size)
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                outBuf.get(bytes)
                                onEncodedFrame(bufferInfo.flags, bufferInfo.presentationTimeUs, bytes)
                            }
                            codec.releaseOutputBuffer(index, false)
                        }
                    } catch (e: Exception) {
                        if (isEncoding.get()) {
                            onError("Codificador de pantalla detenido: ${e.message ?: "error de hardware"}")
                        }
                        break
                    }
                }
            }
        }.onFailure { err ->
            stopSenderEncoding()
            onError("No se pudo iniciar la captura de pantalla en este teléfono: ${err.message}")
        }
    }

    fun stopSenderEncoding() {
        isEncoding.set(false)
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { encoder?.stop() }
        runCatching { encoder?.release() }
        encoder = null
        runCatching { inputSurface?.release() }
        inputSurface = null
        runCatching { encoderThread?.quitSafely() }
        encoderThread = null
    }

    /**
     * Inicializa el decodificador H.264 sobre el SurfaceView del teléfono receptor.
     */
    fun startReceiverDecoder(
        surface: Surface,
        width: Int,
        height: Int,
        onError: (String) -> Unit
    ) {
        synchronized(decoderLock) {
            stopReceiverDecoder()
            if (!supportsAvcHardwareOrSoftware()) {
                onError("Este dispositivo no soporta decodificación H.264 en tiempo real.")
                return
            }
            runCatching {
                val format = MediaFormat.createVideoFormat(
                    MediaFormat.MIMETYPE_VIDEO_AVC,
                    width.coerceAtLeast(360),
                    height.coerceAtLeast(640)
                )
                val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, surface, null, 0)
                codec.start()
                decoder = codec
                isDecoding.set(true)
            }.onFailure { err ->
                stopReceiverDecoder()
                onError("Error al preparar decodificador de video: ${err.message}")
            }
        }
    }

    /**
     * Alimenta un cuadro H.264 recibido por USB hacia la superficie de video en vivo.
     */
    fun feedEncodedFrame(flags: Int, ptsUs: Long, data: ByteArray) {
        synchronized(decoderLock) {
            val codec = decoder ?: return
            if (!isDecoding.get()) return
            runCatching {
                val inIndex = codec.dequeueInputBuffer(10_000)
                if (inIndex >= 0) {
                    val inBuf = codec.getInputBuffer(inIndex)
                    inBuf?.clear()
                    inBuf?.put(data)
                    codec.queueInputBuffer(inIndex, 0, data.size, ptsUs, flags)
                }
                val outInfo = MediaCodec.BufferInfo()
                var outIndex = codec.dequeueOutputBuffer(outInfo, 0)
                while (outIndex >= 0) {
                    codec.releaseOutputBuffer(outIndex, true)
                    outIndex = codec.dequeueOutputBuffer(outInfo, 0)
                }
            }
        }
    }

    fun stopReceiverDecoder() {
        synchronized(decoderLock) {
            isDecoding.set(false)
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            decoder = null
        }
    }
}
