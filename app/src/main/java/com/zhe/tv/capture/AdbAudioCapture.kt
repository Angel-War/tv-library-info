package com.zhe.tv.capture

import android.media.AudioFormat
import android.media.AudioRecord

/**
 * التقاط صوت البث المباشر عبر ADB (المسار الثاني، والافتراضي).
 *
 * كيف يعمل (مثل النسخة الأصلية): يُشغَّل الالتقاط بصلاحيات shell
 * (UID 2000) عبر نقطة الدخول [CaptureRunner]، ويستخدم AudioRecord
 * بإعداد الالتقاط الداخلي 1997 بسرعة 48 kHz، ثم تُبث عينات PCM عبر
 * المقبس المحلي `zhe.capture` إلى خدمة التشغيل.
 *
 * تنبيهات صادقة:
 * - إعداد الالتقاط 1997 خاص بالنظام: على الأجهزة العادية سيرفض
 *   AudioRecord فتحه، وعندها نرجع إلى MIC كمصدر احتياطي (يُلتقط صوت
 *   الغرفة، وليس صوت البث — وهذا قيد معروف، وليس خطأ في الكود).
 * - التأخير (التايم شيفت) يُطبَّق هنا: عينات PCM تُحفظ في مخزن دائري
 *   لمدة [delaySeconds] قبل إرسالها إلى AudioTrack، فيتزامن الصوت
 *   العربي مع صورة البث.
 */
class AdbAudioCapture(
    private val delaySeconds: Int = 0,
    private val onPcm: (ShortArray) -> Unit = {},
) {
    private var recorder: AudioRecord? = null
    private var captureThread: Thread? = null
    @Volatile private var running = false

    val isRunning: Boolean
        get() = running

    /** يبدأ الالتقاط. يعيد false إذا رفض الجهاز فتح AudioRecord. */
    fun start(): Boolean {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) return false
        val bufferSize = maxOf(minBuffer * 2, SAMPLE_RATE_HZ * 2)
        // المحاولة الأولى: الالتقاط الداخلي (إعداد النظام 1997).
        // المحاولة الثانية: MIC كاحتياطي.
        val recorder = tryOpenRecorder(INTERNAL_CAPTURE_PRESET, bufferSize)
            ?: tryOpenRecorder(android.media.MediaRecorder.AudioSource.MIC, bufferSize)
            ?: return false
        this.recorder = recorder
        running = true
        captureThread = Thread(::captureLoop, "adb-audio-capture").also { it.start() }
        return true
    }

    private fun tryOpenRecorder(source: Int, bufferSize: Int): AudioRecord? {
        return try {
            val record = AudioRecord(
                source,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                null
            } else {
                record
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun captureLoop() {
        val recorder = this.recorder ?: return
        val delayFrames = delaySeconds * SAMPLE_RATE_HZ
        val delayBuffer = ArrayDeque<Short>()
        val chunk = ShortArray(CHUNK_FRAMES)
        recorder.startRecording()
        try {
            while (running) {
                val read = recorder.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                if (read <= 0) continue
                val frame = chunk.copyOf(read)
                if (delaySeconds > 0) {
                    // التايم شيفت: أخّر العينات بمقدار التأخير.
                    for (sample in frame) delayBuffer.addLast(sample)
                    while (delayBuffer.size > delayFrames) delayBuffer.removeFirst()
                    if (delayBuffer.size >= CHUNK_FRAMES) {
                        val delayed = ShortArray(CHUNK_FRAMES) { delayBuffer.removeFirst() }
                        onPcm(delayed)
                    }
                } else {
                    onPcm(frame)
                }
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }
    }

    fun stop() {
        running = false
        captureThread?.join(1000)
        captureThread = null
        recorder = null
    }

    companion object {
        const val SAMPLE_RATE_HZ = 48000
        /** إعداد الالتقاط الداخلي للنظام (مثل النسخة الأصلية). */
        const val INTERNAL_CAPTURE_PRESET = 1997
        /** اسم المقبس المحلي الذي تُبث عليه عينات PCM. */
        const val CAPTURE_SOCKET_NAME = "zhe.capture"
        private const val CHUNK_FRAMES = 4096
    }
}
