package com.zhe.tv.capture

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteBuffer

/**
 * يستخرج بصمة طاقة الصوت المرفوع (ملف mp3/aac/…) لمقارنتها بصوت البث.
 *
 * يستخدم MediaExtractor + MediaCodec لفكّ ترميز الملف إلى PCM
 * (16-bit، 48 kHz قدر الإمكان)، ثم يحوّل العينات إلى بصمة طاقة
 * عبر [AudioMatcher.envelopeFromPcm].
 *
 * يعمل فقط مع الملفات المحلية. قنوات الروابط تُنزَّل أولاً إلى ملف
 * مؤقت من قِبل المتصل قبل استدعاء هذه الدالة؛ وإن تعذّر فكّ الملف
 * تعيد الدالة مصفوفة فارغة، وعندها تعتمد المزامنة على تأخير الفيديو
 * اليدوي بدلاً من المطابقة التلقائية.
 */
object UploadedAudioEnvelope {

    /** أقصى مدة تُقرأ من الملف المرفوع للمطابقة (60 ثانية). */
    private const val MAX_SECONDS = 60

    /**
     * يعيد بصمة طاقة الملف المرفوع، أو مصفوفة فارغة عند الفشل.
     * @param file ملف صوتي محلي (mp3/aac/wav/…).
     */
    fun fromFile(file: File): FloatArray {
        if (!file.exists() || !file.canRead()) return FloatArray(0)
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
        } catch (_: Exception) {
            return FloatArray(0)
        }
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val candidate = extractor.getTrackFormat(i)
            val mime = candidate.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = candidate
                break
            }
        }
        if (trackIndex < 0 || format == null) {
            extractor.release()
            return FloatArray(0)
        }
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return FloatArray(0)
        val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE, 48000)
        val codec = try {
            MediaCodec.createDecoderByType(mime)
        } catch (_: Exception) {
            extractor.release()
            return FloatArray(0)
        }
        extractor.selectTrack(trackIndex)
        val pcm = mutableListOf<Short>()
        val maxSamples = sampleRate * MAX_SECONDS
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val timeoutUs = 10_000L
            while (!outputDone && pcm.size < maxSamples) {
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(timeoutUs)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex) ?: break
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inputIndex, 0, 0, 0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inputIndex, 0, sampleSize,
                                extractor.sampleTime, 0,
                            )
                            extractor.advance()
                        }
                    }
                }
                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                if (outputIndex >= 0) {
                    val outputBuffer: ByteBuffer? = codec.getOutputBuffer(outputIndex)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        val bytes = ByteArray(bufferInfo.size)
                        outputBuffer.get(bytes)
                        for (i in bytes.indices step 2) {
                            if (pcm.size >= maxSamples) break
                            val low = bytes[i].toInt() and 0xFF
                            val high = bytes[i + 1].toInt()
                            pcm += ((high shl 8) or low).toShort()
                        }
                    }
                    codec.releaseOutputBuffer(outputIndex, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }
        } catch (_: Exception) {
            return FloatArray(0)
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            extractor.release()
        }
        if (pcm.isEmpty()) return FloatArray(0)
        // إذا كان الصوت ستيريو، خذ القناة اليسرى فقط للبصمة.
        val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT, 1)
        val mono = if (channelCount > 1) {
            ShortArray(pcm.size / channelCount) { i -> pcm[i * channelCount] }
        } else {
            pcm.toShortArray()
        }
        return AudioMatcher.envelopeFromPcm(mono, sampleRate)
    }
}
