package com.zhe.tv.audio

/**
 * يتحكم في تأخير المزامنة (التايم شيفت) بين الصورة والصوت.
 *
 * الفكرة: صوت القناة العربية المرفوع يصل عادةً قبل صورة البث المباشر
 * أو بعدها بثوانٍ. التأخير يضبط الفرق:
 * - لقناة من ملف/رابط: نبدأ التشغيل من موضع = مدة التأخير (seek).
 * - للبث المباشر: نُبقي عينات PCM في مخزن دائري لمدة التأخير قبل إرسالها
 *   إلى مكبّر الصوت (انظر [com.zhe.tv.capture.AdbAudioCapture]).
 *
 * النطاق المسموح: 0–60 ثانية، مثل النسخة الأصلية.
 */
class DelayController(initialDelaySeconds: Int = 0) {

    var delaySeconds: Int = initialDelaySeconds.coerceIn(MIN_DELAY, MAX_DELAY)
        set(value) {
            field = value.coerceIn(MIN_DELAY, MAX_DELAY)
        }

    /** التأخير بالمللي ثانية — ما يحتاجه ExoPlayer و AudioTrack. */
    val delayMillis: Long
        get() = delaySeconds * 1000L

    /** كم عينة PCM (48 kHz، ستيريو، 16-bit) يغطيها التأخير. */
    fun delayFrames(sampleRateHz: Int = SAMPLE_RATE_HZ): Int =
        delaySeconds * sampleRateHz

    companion object {
        const val MIN_DELAY = 0
        const val MAX_DELAY = 60
        const val SAMPLE_RATE_HZ = 48000
    }
}
