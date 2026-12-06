package com.zhe.tv.audio

/**
 * يقرأ قوائم تشغيل القنوات الصوتية من نص.
 * الصيغ المدعومة (مثل النسخة الأصلية):
 * - M3U / M3U8: أسطر `#EXTINF:-1,اسم القناة` يليها سطر المصدر (ملف أو رابط).
 * - CFG / TXT: سطر لكل قناة بصيغة `الاسم=المصدر` أو `الاسم|المصدر`.
 *
 * القيود (مثل الأصل): الملف حتى 2 ميجابايت، وحتى 500 قناة.
 */
object PlaylistParser {

    const val MAX_FILE_BYTES = 2 * 1024 * 1024
    const val MAX_CHANNELS = 500

    /** يحلّل نص قائمة تشغيل ويعيد القنوات الصوتية الموجودة فيه. */
    fun parse(text: String, defaultKind: AudioChannel.ChannelKind): List<AudioChannel> {
        val channels = mutableListOf<AudioChannel>()
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        var pendingName: String? = null
        var index = 0

        for (line in lines) {
            if (channels.size >= MAX_CHANNELS) break
            when {
                line.startsWith("#EXTM3U") -> {
                    // رأس قائمة M3U — لا قناة هنا.
                }
                line.startsWith("#EXTINF") -> {
                    // "#EXTINF:-1,اسم القناة" — الاسم بعد آخر فاصلة.
                    pendingName = line.substringAfterLast(",").trim().ifEmpty { null }
                }
                line.startsWith("#") -> {
                    // تعليق آخر — يُتجاهل.
                }
                line.contains("=") && !line.startsWith("http") && !line.startsWith("/") -> {
                    // صيغة CFG/TXT: الاسم=المصدر
                    val name = line.substringBefore("=").trim()
                    val source = line.substringAfter("=").trim()
                    if (source.isNotEmpty()) {
                        channels += AudioChannel(
                            id = "ch_${index++}",
                            name = name.ifEmpty { "قناة ${index}" },
                            source = source,
                            kind = kindOf(source, defaultKind),
                        )
                    }
                }
                line.contains("|") -> {
                    val name = line.substringBefore("|").trim()
                    val source = line.substringAfter("|").trim()
                    if (source.isNotEmpty()) {
                        channels += AudioChannel(
                            id = "ch_${index++}",
                            name = name.ifEmpty { "قناة ${index}" },
                            source = source,
                            kind = kindOf(source, defaultKind),
                        )
                    }
                }
                else -> {
                    // سطر مصدر وحده (يتبع #EXTINF في M3U، أو قناة بلا اسم).
                    channels += AudioChannel(
                        id = "ch_${index++}",
                        name = pendingName ?: "قناة ${index}",
                        source = line,
                        kind = kindOf(line, defaultKind),
                    )
                    pendingName = null
                }
            }
        }
        return channels
    }

    /**
     * يحدد نوع القناة من المصدر: رابط http(s) ← URL، مسار ملف مطلق ← FILE،
     * ومصدر نسبي بلا بادئة يأخذ [defaultKind] (قائمة محمّلة من رابط
     * غالباً تشير إلى روابط نسبية).
     */
    private fun kindOf(
        source: String,
        defaultKind: AudioChannel.ChannelKind,
    ): AudioChannel.ChannelKind =
        if (source.startsWith("http://") || source.startsWith("https://")) {
            AudioChannel.ChannelKind.URL
        } else if (source.startsWith("/") || source.startsWith("content://") ||
            source.startsWith("file://")
        ) {
            AudioChannel.ChannelKind.FILE
        } else {
            defaultKind
        }
}
