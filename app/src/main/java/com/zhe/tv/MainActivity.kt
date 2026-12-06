package com.zhe.tv

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.zhe.tv.service.AudioChannelService
import com.zhe.tv.ui.AudioChannelsFragment
import com.zhe.tv.ui.HelpFragment
import com.zhe.tv.ui.SettingsFragment

/**
 * الشاشة الرئيسية (أفقية، Leanback).
 *
 * ثلاث تبويبات — مثل النسخة الأصلية:
 * - "الصوتيات": قائمة القنوات الصوتية العربية (ملف أو رابط) وتشغيلها.
 * - "الإعداد": تأخير الفيديو 0–60 ثانية، QuietSync، طريقة الالتقاط،
 *   إعداد ADB، التحديثات، التشغيل التلقائي.
 * - "المساعدة": شرح طريقة الاستخدام خطوة بخطوة.
 *
 * الواجهة مبنية بملفات XML (res/layout/) — ليست كوداً برمجياً مثل
 * النسخة الأصلية، حتى يسهل تعديلها من Android Studio.
 * النشاط يربط خدمة التشغيل [AudioChannelService] ويمررها للتبويبات.
 */
class MainActivity : AppCompatActivity() {

    private var audioService: AudioChannelService? = null
    private var serviceBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            audioService = (binder as AudioChannelService.LocalBinder).service()
            serviceBound = true
            (currentFragment as? AudioChannelsFragment)?.attachService(audioService)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            audioService = null
            serviceBound = false
        }
    }

    private val currentFragment: Fragment?
        get() = supportFragmentManager.findFragmentById(R.id.fragment_container)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.tab_audio).setOnClickListener { showTab(Tab.AUDIO) }
        findViewById<Button>(R.id.tab_settings).setOnClickListener { showTab(Tab.SETTINGS) }
        findViewById<Button>(R.id.tab_help).setOnClickListener { showTab(Tab.HELP) }
        if (savedInstanceState == null) showTab(Tab.AUDIO)
        // تشغيل الخدمة في الخلفية حتى تبقى القناة تعمل بعد الخروج.
        startService(Intent(this, AudioChannelService::class.java))
    }

    override fun onStart() {
        super.onStart()
        bindService(
            Intent(this, AudioChannelService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE,
        )
    }

    override fun onStop() {
        super.onStop()
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }

    private fun showTab(tab: Tab) {
        val fragment: Fragment = when (tab) {
            Tab.AUDIO -> AudioChannelsFragment()
            Tab.SETTINGS -> SettingsFragment()
            Tab.HELP -> HelpFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
        updateTabStyles(tab)
    }

    private fun updateTabStyles(selected: Tab) {
        val audio = findViewById<Button>(R.id.tab_audio)
        val settings = findViewById<Button>(R.id.tab_settings)
        val help = findViewById<Button>(R.id.tab_help)
        val selectedColor = getColor(R.color.tab_selected)
        val normalColor = getColor(R.color.tab_normal)
        audio.setBackgroundColor(if (selected == Tab.AUDIO) selectedColor else normalColor)
        settings.setBackgroundColor(if (selected == Tab.SETTINGS) selectedColor else normalColor)
        help.setBackgroundColor(if (selected == Tab.HELP) selectedColor else normalColor)
    }

    private enum class Tab { AUDIO, SETTINGS, HELP }
}
