package com.zhe.tv.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * فحص التحديثات الذاتية — نسخة بسيطة وشفافة.
 *
 * النسخة الأصلية كانت تتصل بخادم relay خاص بالمطوّر وتقرأ JSON فيه
 * كود النسخة ورابطها وبصمتها، وفيها مفتاح إيقاف عن بُعد. هذه النسخة
 * لا تحتوي أي خادم افتراضي ولا أي مفتاح إيقاف عن بُعد: المستخدم يضع
 * رابط فحص التحديثات بنفسه في الإعدادات، والفحص يقرأ JSON بسيطاً:
 *   {"versionCode": 30, "versionName": "0.8.13", "url": "https://…apk",
 *    "notes": "…"}
 * إذا كان versionCode أكبر من الحالي، يُعاد [UpdateInfo] للمتصل
 * ليقرر التحديث. التثبيت يحتاج صلاحية REQUEST_INSTALL_PACKAGES.
 */
object UpdateChecker {

    /** يفحص الرابط ويعيد معلومات التحديث إن وُجدت، أو null. */
    suspend fun check(updateUrl: String, currentVersionCode: Int): UpdateInfo? {
        if (updateUrl.isBlank()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(updateUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.requestMethod = "GET"
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
                val body = connection.inputStream.bufferedReader().readText()
                val json = JSONObject(body)
                val versionCode = json.optInt("versionCode", 0)
                if (versionCode <= currentVersionCode) return@runCatching null
                UpdateInfo(
                    versionCode = versionCode,
                    versionName = json.optString("versionName", ""),
                    downloadUrl = json.optString("url", ""),
                    notes = json.optString("notes", ""),
                )
            }.getOrNull()
        }
    }

    data class UpdateInfo(
        val versionCode: Int,
        val versionName: String,
        val downloadUrl: String,
        val notes: String,
    )
}
