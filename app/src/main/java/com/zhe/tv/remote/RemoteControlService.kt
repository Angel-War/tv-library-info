package com.zhe.tv.remote

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.zhe.tv.MainActivity
import com.zhe.tv.service.AudioChannelService

/**
 * خدمة الريموت (AccessibilityService) — مثل ZheKeyService الأصلية.
 *
 * الأوامر (على ريموت الريسيفر):
 * - زر AUDIO الأحمر، ضغطة واحدة: يبدّل بين الصوتية العربية وصوت
 *   القناة، للقناة المتزامنة أصلاً فقط.
 * - زر AUDIO الأحمر، ضغطتان سريعتان: يفتح لوحة القنوات على الشاشة —
 *   ومنها يختار المستخدم القناة ويضغط "زامن الآن".
 * - F1 + رقم (1–9): يختار القناة الصوتية العربية رقم N من القائمة.
 *   الاختيار وحده لا يزامن ولا يشغّل — صوت القناة يعود، ويجب
 *   المزامنة من جديد من اللوحة.
 *
 * التفعيل: الإعدادات → إمكانية الوصول → AngelWar → تفعيل الخدمة.
 * الخدمة لا تقرأ محتوى الشاشة ولا تجمع بيانات؛ مهمتها الوحيدة
 * اعتراض مفاتيح الريموت المذكورة أعلاه.
 */
class RemoteControlService : AccessibilityService() {

    private var lastAudioButtonPressMs = 0L
    private var f1Held = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // لا نحتاج أحداث إمكانية الوصول — نعترض المفاتيح فقط.
    }

    override fun onInterrupt() {
        // لا شيء لتنظيفه.
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val now = event.eventTime
        return when (event.keyCode) {
            KeyEvent.KEYCODE_F1 -> {
                f1Held = true
                true
            }
            KeyEvent.KEYCODE_PROG_RED -> {
                if (now - lastAudioButtonPressMs < DOUBLE_PRESS_MS) {
                    // ضغطة مزدوجة: افتح لوحة القنوات على الشاشة.
                    openPanel()
                } else {
                    // ضغطة واحدة: بدّل تشغيل القناة المتزامنة فقط.
                    togglePlayback()
                }
                lastAudioButtonPressMs = now
                true
            }
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> {
                if (f1Held) {
                    val number = event.keyCode - KeyEvent.KEYCODE_1 + 1
                    selectChannelByNumber(number)
                    f1Held = false
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    private fun togglePlayback() {
        val intent = Intent(this, AudioChannelService::class.java).apply {
            action = AudioChannelService.ACTION_TOGGLE_PLAYBACK
        }
        startService(intent)
    }

    /** يختار القناة رقم [number] — اختيار فقط، بلا مزامنة وبلا تشغيل. */
    private fun selectChannelByNumber(number: Int) {
        val intent = Intent(this, AudioChannelService::class.java).apply {
            action = AudioChannelService.ACTION_SELECT_CHANNEL
            putExtra(AudioChannelService.EXTRA_CHANNEL_NUMBER, number)
        }
        startService(intent)
    }

    /** يفتح لوحة القنوات الصوتية على الشاشة. */
    private fun openPanel() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    companion object {
        private const val DOUBLE_PRESS_MS = 400L
    }
}
