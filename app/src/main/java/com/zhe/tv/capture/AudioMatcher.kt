package com.zhe.tv.capture

import kotlin.math.sqrt

/**
 * مزامنة الصوت المرفوع مع البث المباشر (قلب التايم شيفت).
 *
 * المشكلة: ملف التعليق العربي الذي يرفعه المستخدم لا يبدأ في نفس لحظة
 * البث المباشر للمباراة. الحل: نقارن "بصمة" طاقة الصوت — متوسط الطاقة
 * في نوافذ 100ms — بين الملف المرفوع ولقطة من صوت البث المباشر، ونبحث
 * عن الإزاحة الزمنية التي تجعل البصمتين متطابقتين بأعلى ارتباط.
 * هذه الإزاحة هي مقدار التايم شيفت المطلوب.
 *
 * الطريقة خفيفة عمداً (لا تحتاج مكتبات تعلّم آلي): ارتباط مُطبَّع
 * لبصمات الطاقة، ببحث في نافذة ±60 ثانية — نفس حدود تأخير الفيديو.
 * الدقة العملية تعتمد على جودة الملف المرفوع: كلما كان التعليق واضحاً
 * وفيه صمت/كلام متنوع، كانت المزامنة أدق.
 */
object AudioMatcher {

    /** طول نافذة الطاقة بالمللي ثانية. */
    const val WINDOW_MS = 100

    /** أقصى إزاحة نبحث عنها، بالثواني (±60 ثانية). */
    const val MAX_LAG_SECONDS = 60

    /**
     * يحسب إزاحة المزامنة بالثواني.
     * @param uploadedEnvelope بصمة طاقة الصوت المرفوع (قيمة لكل 100ms).
     * @param liveEnvelope بصمة طاقة صوت البث المباشر (قيمة لكل 100ms).
     * @return الإزاحة بالثواني (موجبة = الصوت المرفوع متأخر عن البث)،
     *         ودرجة الثقة 0..1 في [SyncResult.confidence].
     *         إذا كانت الثقة أقل من 0.3 فالمزامنة غير موثوقة.
     */
    fun findLagSeconds(
        uploadedEnvelope: FloatArray,
        liveEnvelope: FloatArray,
    ): SyncResult {
        if (uploadedEnvelope.isEmpty() || liveEnvelope.isEmpty()) {
            return SyncResult(0f, 0f)
        }
        val windowsPerSecond = 1000 / WINDOW_MS
        val maxLagWindows = MAX_LAG_SECONDS * windowsPerSecond
        var bestLag = 0
        var bestScore = Float.NEGATIVE_INFINITY
        val overlap = minOf(uploadedEnvelope.size, liveEnvelope.size)
        if (overlap < windowsPerSecond) return SyncResult(0f, 0f)

        for (lag in -maxLagWindows..maxLagWindows) {
            var dot = 0f
            var normA = 0f
            var normB = 0f
            var count = 0
            for (i in 0 until overlap) {
                val j = i + lag
                if (j < 0 || j >= liveEnvelope.size) continue
                val a = uploadedEnvelope[i]
                val b = liveEnvelope[j]
                dot += a * b
                normA += a * a
                normB += b * b
                count++
            }
            if (count < windowsPerSecond || normA == 0f || normB == 0f) continue
            val score = dot / sqrt(normA * normB)
            if (score > bestScore) {
                bestScore = score
                bestLag = lag
            }
        }
        val lagSeconds = bestLag.toFloat() / windowsPerSecond
        val confidence = if (bestScore == Float.NEGATIVE_INFINITY) 0f else bestScore.coerceIn(0f, 1f)
        return SyncResult(lagSeconds, confidence)
    }

    /** يحوّل عينات PCM (16-bit) إلى بصمة طاقة: قيمة RMS لكل 100ms. */
    fun envelopeFromPcm(pcm16: ShortArray, sampleRateHz: Int = 48000): FloatArray {
        val samplesPerWindow = sampleRateHz * WINDOW_MS / 1000
        if (samplesPerWindow <= 0) return FloatArray(0)
        val windows = pcm16.size / samplesPerWindow
        return FloatArray(windows) { w ->
            var sum = 0.0
            for (i in 0 until samplesPerWindow) {
                val s = pcm16[w * samplesPerWindow + i].toDouble() / Short.MAX_VALUE
                sum += s * s
            }
            sqrt(sum / samplesPerWindow).toFloat()
        }
    }

    data class SyncResult(
        /** الإزاحة بالثواني. */
        val lagSeconds: Float,
        /** الثقة 0..1 — أقل من 0.3 تعني مزامنة غير موثوقة. */
        val confidence: Float,
    )
}
