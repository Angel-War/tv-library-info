package com.zhe.tv.util

import android.content.Context
import android.content.SharedPreferences

/**
 * كل إعدادات التطبيق في مكان واحد، بأسماء واضحة.
 * القيم الافتراضية مطابقة لسلوك النسخة الأصلية:
 * تأخير الفيديو 0 ثانية، QuietSync مفعّل، الالتقاط عبر ADB.
 */
class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** تأخير الفيديو/الصوت بالثواني (0–60). */
    var videoDelaySeconds: Int
        get() = prefs.getInt(KEY_VIDEO_DELAY, 0).coerceIn(0, MAX_DELAY_SECONDS)
        set(value) = prefs.edit().putInt(KEY_VIDEO_DELAY, value.coerceIn(0, MAX_DELAY_SECONDS)).apply()

    /** كتم صوت التلفزيون أثناء تشغيل القناة الصوتية العربية، وإعادته بعدها. */
    var quietSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_QUIET_SYNC, true)
        set(value) = prefs.edit().putBoolean(KEY_QUIET_SYNC, value).apply()

    /** طريقة التقاط صوت البث المباشر: ADB أو DVB. */
    var captureMode: CaptureMode
        get() = CaptureMode.valueOf(
            prefs.getString(KEY_CAPTURE_MODE, CaptureMode.ADB.name) ?: CaptureMode.ADB.name,
        )
        set(value) = prefs.edit().putString(KEY_CAPTURE_MODE, value.name).apply()

    /** آخر قناة صوتية عربية اختارها المستخدم. */
    var lastChannelId: String?
        get() = prefs.getString(KEY_LAST_CHANNEL, null)
        set(value) = prefs.edit().putString(KEY_LAST_CHANNEL, value).apply()

    /** تشغيل الخدمة تلقائياً مع إقلاع الجهاز. */
    var autoStartOnBoot: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_START, value).apply()

    /** رابط فحص التحديثات (اختياري — يضعه المستخدم، لا يوجد خادم افتراضي). */
    var updateUrl: String
        get() = prefs.getString(KEY_UPDATE_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_UPDATE_URL, value).apply()

    /** مستوى صوت القناة العربية (0–100). */
    var channelVolume: Int
        get() = prefs.getInt(KEY_VOLUME, 100).coerceIn(0, 100)
        set(value) = prefs.edit().putInt(KEY_VOLUME, value.coerceIn(0, 100)).apply()

    /**
     * وضع المزامنة (مثل النسخة الأصلية — المزامنة شبه تلقائية فقط،
     * ولا تتم أبداً تلقائياً عند فتح قناة):
     * - AUDIO_ONLY: "الصوتية فقط" — تُكتم قناة البث فور بدء المزامنة.
     * - CHANNEL_UNTIL_SYNCED: "صوت القناة حتى تنجح المزامنة ثم الصوتية" —
     *   يبقى صوت القناة حتى تنجح المزامنة، ثم تُكتم القناة وتُشغَّل الصوتية.
     */
    var syncMode: SyncMode
        get() = SyncMode.valueOf(
            prefs.getString(KEY_SYNC_MODE, SyncMode.CHANNEL_UNTIL_SYNCED.name)
                ?: SyncMode.CHANNEL_UNTIL_SYNCED.name,
        )
        set(value) = prefs.edit().putString(KEY_SYNC_MODE, value.name).apply()

    enum class SyncMode { AUDIO_ONLY, CHANNEL_UNTIL_SYNCED }

    enum class CaptureMode { ADB, DVB }

    companion object {
        const val PREFS_NAME = "angelwar_prefs"
        const val MAX_DELAY_SECONDS = 60
        const val KEY_VIDEO_DELAY = "video_delay_seconds"
        const val KEY_QUIET_SYNC = "quiet_sync_enabled"
        const val KEY_CAPTURE_MODE = "capture_mode"
        const val KEY_LAST_CHANNEL = "last_channel_id"
        const val KEY_AUTO_START = "auto_start_on_boot"
        const val KEY_UPDATE_URL = "update_url"
        const val KEY_VOLUME = "channel_volume"
        const val KEY_SYNC_MODE = "sync_mode"
    }
}
