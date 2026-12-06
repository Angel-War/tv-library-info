package com.zhe.tv.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.zhe.tv.BuildConfig
import com.zhe.tv.R
import com.zhe.tv.remote.LocalAdbSetup
import com.zhe.tv.update.UpdateChecker
import com.zhe.tv.util.AppPreferences
import kotlinx.coroutines.launch

/**
 * تبويب "الإعداد":
 * - تأخير الفيديو (التايم شيفت) 0–60 ثانية.
 * - QuietSync: كتم صوت التلفزيون أثناء التعليق العربي.
 * - طريقة الالتقاط: ADB أو DVB.
 * - إعداد ADB المحلي (المنفذ 5556).
 * - رابط فحص التحديثات + زر فحص.
 * - التشغيل التلقائي مع الإقلاع.
 */
class SettingsFragment : Fragment() {

    private lateinit var prefs: AppPreferences

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        return inflater.inflate(R.layout.fragment_settings, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = AppPreferences(requireContext())

        // تأخير الفيديو 0–60 ثانية.
        val delayLabel = view.findViewById<TextView>(R.id.delay_label)
        val delaySeek = view.findViewById<SeekBar>(R.id.delay_seekbar)
        delaySeek.max = AppPreferences.MAX_DELAY_SECONDS
        delaySeek.progress = prefs.videoDelaySeconds
        fun refreshDelayLabel() {
            delayLabel.text = getString(R.string.delay_value, prefs.videoDelaySeconds)
        }
        refreshDelayLabel()
        delaySeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                prefs.videoDelaySeconds = progress
                refreshDelayLabel()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        // QuietSync.
        view.findViewById<Switch>(R.id.switch_quiet_sync).apply {
            isChecked = prefs.quietSyncEnabled
            setOnCheckedChangeListener { _, checked -> prefs.quietSyncEnabled = checked }
        }

        // طريقة الالتقاط: زر يبدّل بين ADB و DVB.
        val captureButton = view.findViewById<Button>(R.id.btn_capture_mode)
        fun refreshCaptureButton() {
            captureButton.text = getString(
                R.string.capture_mode_value,
                if (prefs.captureMode == AppPreferences.CaptureMode.DVB) "DVB" else "ADB",
            )
        }
        refreshCaptureButton()
        captureButton.setOnClickListener {
            prefs.captureMode =
                if (prefs.captureMode == AppPreferences.CaptureMode.ADB) {
                    AppPreferences.CaptureMode.DVB
                } else {
                    AppPreferences.CaptureMode.ADB
                }
            refreshCaptureButton()
        }

        // إعداد ADB المحلي (المنفذ 5556).
        view.findViewById<Button>(R.id.btn_setup_adb).setOnClickListener {
            val ok = LocalAdbSetup(requireContext()).enableAdbOverNetwork()
            Toast.makeText(
                requireContext(),
                if (ok) R.string.adb_enabled else R.string.adb_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }

        // التشغيل التلقائي مع الإقلاع.
        view.findViewById<Switch>(R.id.switch_auto_start).apply {
            isChecked = prefs.autoStartOnBoot
            setOnCheckedChangeListener { _, checked -> prefs.autoStartOnBoot = checked }
        }

        // فحص التحديثات.
        val updateInput = view.findViewById<EditText>(R.id.input_update_url)
        updateInput.setText(prefs.updateUrl)
        view.findViewById<Button>(R.id.btn_check_update).setOnClickListener {
            val url = updateInput.text.toString().trim()
            prefs.updateUrl = url
            lifecycleScope.launch {
                val info = UpdateChecker.check(url, BuildConfig.VERSION_CODE)
                Toast.makeText(
                    requireContext(),
                    if (info != null) {
                        getString(R.string.update_available, info.versionName)
                    } else {
                        getString(R.string.no_update)
                    },
                    Toast.LENGTH_LONG,
                ).show()
            }
        }

        view.findViewById<TextView>(R.id.version_label).text =
            getString(R.string.version_value, BuildConfig.VERSION_NAME)
    }
}
