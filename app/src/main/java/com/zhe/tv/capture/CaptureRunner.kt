package com.zhe.tv.capture

import android.net.LocalServerSocket
import android.net.LocalSocket
import java.io.IOException

/**
 * نقطة دخول الالتقاط عبر ADB (مطابقة لفكرة ZheCaptureMain الأصلية).
 *
 * تُشغَّل بصلاحيات shell (UID 2000) من الكمبيوتر، مثلاً:
 *   adb shell app_process /system/bin com.zhe.tv.capture.CaptureRunner
 *
 * تفتح المقبس المحلي `zhe.capture`، وتلتقط صوت البث بسرعة 48 kHz
 * عبر [AdbAudioCapture]، وتبث عينات PCM (16-bit ستيريو) إلى كل عميل
 * متصل بالمقبس — وخدمة التشغيل هي العميل الأول.
 *
 * هذه نقطة دخول مستقلة عن التطبيق (لا واجهة لها)، وتُوقف بإغلاق
 * المقبس أو بقتل العملية.
 */
object CaptureRunner {

    @JvmStatic
    fun main(args: Array<String>) {
        val delaySeconds = args.firstOrNull()?.toIntOrNull() ?: 0
        var server: LocalServerSocket? = null
        try {
            server = LocalServerSocket(AdbAudioCapture.CAPTURE_SOCKET_NAME)
            println("CaptureRunner: listening on ${AdbAudioCapture.CAPTURE_SOCKET_NAME}")
            while (true) {
                val client: LocalSocket = server.accept()
                println("CaptureRunner: client connected")
                streamToClient(client, delaySeconds)
            }
        } catch (e: IOException) {
            System.err.println("CaptureRunner failed: ${e.message}")
        } finally {
            runCatching { server?.close() }
        }
    }

    private fun streamToClient(client: LocalSocket, delaySeconds: Int) {
        val output = client.outputStream
        val capture = AdbAudioCapture(delaySeconds) { pcm ->
            try {
                val bytes = ByteArray(pcm.size * 2)
                for (i in pcm.indices) {
                    val value = pcm[i].toInt()
                    bytes[i * 2] = (value and 0xFF).toByte()
                    bytes[i * 2 + 1] = ((value shr 8) and 0xFF).toByte()
                }
                output.write(bytes)
                output.flush()
            } catch (_: IOException) {
                // انقطع العميل — نوقف البث له.
                captureRef?.stop()
            }
        }
        captureRef = capture
        if (!capture.start()) {
            System.err.println("CaptureRunner: AudioRecord could not start")
            runCatching { client.close() }
            return
        }
        // نبقى متصلين حتى ينقطع العميل.
        try {
            while (client.isConnected && capture.isRunning) {
                Thread.sleep(500)
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            capture.stop()
            runCatching { client.close() }
        }
    }

    @Volatile
    private var captureRef: AdbAudioCapture? = null
}
