package com.zhe.tv.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zhe.tv.service.AudioChannelService
import com.zhe.tv.util.AppPreferences

/**
 * التشغيل مع إقلاع الجهاز (مطابق لـ KeyGuard الأصلية في دورها).
 *
 * عند BOOT_COMPLETED: إذا كان "التشغيل التلقائي" مفعّلاً في الإعدادات،
 * تُشغَّل خدمة القناة الصوتية في الخلفية. وإلا لا يحدث شيء.
 * يحتاج صلاحية RECEIVE_BOOT_COMPLETED (مُعلنة في الـ Manifest).
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = AppPreferences(context)
        if (!prefs.autoStartOnBoot) return
        val serviceIntent = Intent(context, AudioChannelService::class.java)
        context.startForegroundService(serviceIntent)
    }
}
