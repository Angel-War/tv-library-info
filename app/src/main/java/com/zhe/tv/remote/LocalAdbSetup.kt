package com.zhe.tv.remote

import android.content.Context
import android.provider.Settings
import android.widget.Toast
import com.zhe.tv.R

/**
 * إعداد الوصول المحلي إلى الريسيفر عبر ADB (مثل النسخة الأصلية).
 *
 * الالتقاط عبر ADB يحتاج أن يكون ADB الشبكي مفعّلاً على المنفذ 5556،
 * وأن يعمل الالتقاط بصلاحيات shell. هذا الكلاس يفعّل ADB الشبكي من
 * داخل التطبيق عبر إعدادات النظام الآمنة.
 *
 * يحتاج صلاحية WRITE_SECURE_SETTINGS (مُعلنة في الـ Manifest) — وهي
 * صلاحية نظام لا تُمنح عادةً إلا عبر:
 *   adb shell pm grant com.zhe.tv android.permission.WRITE_SECURE_SETTINGS
 * إذا لم تُمنح، يعيد [enableAdbOverNetwork] false ويعرض رسالة تشرح
 * الأمر السابق للمستخدم.
 */
class LocalAdbSetup(private val context: Context) {

    /** يفعّل ADB الشبكي على المنفذ 5556. يعيد true إذا نجح. */
    fun enableAdbOverNetwork(): Boolean {
        return try {
            Settings.Global.putString(
                context.contentResolver,
                "adb_wifi_enabled", // Settings.Global.ADB_WIFI_ENABLED
                "1",
            )
            Settings.Global.putString(
                context.contentResolver,
                "adb_wifi_port",
                ADB_PORT.toString(),
            )
            true
        } catch (e: SecurityException) {
            Toast.makeText(
                context,
                context.getString(R.string.adb_permission_needed),
                Toast.LENGTH_LONG,
            ).show()
            false
        }
    }

    companion object {
        /** منفذ ADB المحلي (مثل النسخة الأصلية). */
        const val ADB_PORT = 5556
    }
}
