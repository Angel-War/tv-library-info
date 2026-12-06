package com.zhe.tv.audio

/**
 * قناة صوتية عربية يرفعها المستخدم (ملف أو رابط)، وتُطبَّق تلقائياً
 * على قناة بث مباشر لمباراة بتعليق أجنبي.
 *
 * @param id معرّف ثابت للقناة (يُستخدم في الإعدادات والاختصارات).
 * @param name الاسم الذي يظهر في القائمة، مثال: "تعليق عربي — مباراة 1".
 * @param source مصدر الصوت: ملف محلي (مسار أو Uri) أو رابط http(s).
 * @param kind هل المصدر ملف محلي أم رابط.
 * @param matchChannel اسم/معرّف قناة البث المباشر التي تُزامَن معها، إن وُجد.
 */
data class AudioChannel(
    val id: String,
    val name: String,
    val source: String,
    val kind: ChannelKind,
    val matchChannel: String? = null,
) {
    enum class ChannelKind { FILE, URL }

    /** هل هذا مصدر صوتي مباشر (mp3/aac/…) أم قائمة تشغيل؟ */
    val isPlaylist: Boolean
        get() = source.endsWith(".m3u", ignoreCase = true) ||
            source.endsWith(".m3u8", ignoreCase = true) ||
            source.endsWith(".cfg", ignoreCase = true) ||
            source.endsWith(".txt", ignoreCase = true)
}
