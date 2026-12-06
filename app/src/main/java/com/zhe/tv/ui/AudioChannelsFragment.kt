package com.zhe.tv.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.zhe.tv.R
import com.zhe.tv.audio.AudioChannel
import com.zhe.tv.audio.PlaylistParser
import com.zhe.tv.audio.PlaylistScanner
import com.zhe.tv.service.AudioChannelService
import com.zhe.tv.util.AppPreferences

/**
 * تبويب "الصوتيات" — لوحة القنوات التي تفتح على الشاشة، ومنها تتم
 * المزامنة (شبه تلقائية فقط، مثل النسخة الأصلية بالظبط):
 *
 * 1. المستخدم يختار قناة صوتية عربية من القائمة. الاختيار وحده
 *    لا يشغّل شيئاً ولا يزامن — صوت القناة الأصلي يستمر.
 * 2. يختار وضع المزامنة: "الصوتية فقط" أو "صوت القناة حتى تنجح
 *    المزامنة ثم الصوتية".
 * 3. يضغط "زامن الآن"، فيبدأ العمل التلقائي: التقاط صوت البث،
 *    مطابقة الصوت المرفوع، حساب فرق التوقيت، ضبط تأخير الفيديو،
 *    وكتم صوت القناة — حتى تظهر "تمت المزامنة ✓".
 * 4. عند تغيير القناة يعود صوت القناة ويتوقف الصوت العربي،
 *    ويجب المزامنة من جديد.
 *
 * رفع القنوات: "من ملف" (قائمة M3U/CFG/TXT أو ملف صوتي من التخزين
 * أو الفلاشة)، أو "من رابط".
 */
class AudioChannelsFragment : Fragment() {

    private var audioService: AudioChannelService? = null
    private var adapter: AudioChannelAdapter? = null
    private val channels = mutableListOf<AudioChannel>()
    private var selectedChannel: AudioChannel? = null

    private lateinit var scanner: PlaylistScanner
    private lateinit var prefs: AppPreferences
    private var syncStatusView: TextView? = null
    private var syncButton: Button? = null

    private val statusHandler = Handler(Looper.getMainLooper())
    private val statusPoller = object : Runnable {
        override fun run() {
            refreshSyncStatus()
            if (audioService?.syncState == AudioChannelService.SyncState.SYNCING) {
                statusHandler.postDelayed(this, 500)
            }
        }
    }

    fun attachService(service: AudioChannelService?) {
        audioService = service
        service?.let { it.loadedChannels = channels }
        refreshSyncStatus()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        return inflater.inflate(R.layout.fragment_audio_channels, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        scanner = PlaylistScanner(requireContext())
        prefs = AppPreferences(requireContext())
        adapter = AudioChannelAdapter(channels, selectedChannel) { channel -> selectChannel(channel) }
        view.findViewById<RecyclerView>(R.id.channel_list).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@AudioChannelsFragment.adapter
        }
        view.findViewById<Button>(R.id.btn_load_file).setOnClickListener { pickPlaylistFile() }
        view.findViewById<Button>(R.id.btn_load_url).setOnClickListener {
            val url = view.findViewById<EditText>(R.id.input_url).text.toString().trim()
            loadFromUrl(url)
        }
        view.findViewById<Button>(R.id.btn_scan_storage).setOnClickListener { scanStorage() }
        view.findViewById<Button>(R.id.btn_stop).setOnClickListener {
            audioService?.stopPlayback()
            selectedChannel = null
            adapter?.setSelected(null)
            refreshSyncStatus()
            Toast.makeText(requireContext(), R.string.playback_stopped, Toast.LENGTH_SHORT).show()
        }

        // وضع المزامنة: الصوتية فقط / صوت القناة حتى تنجح المزامنة ثم الصوتية.
        val modeAudioOnly = view.findViewById<RadioButton>(R.id.mode_audio_only)
        val modeChannelFirst = view.findViewById<RadioButton>(R.id.mode_channel_first)
        if (prefs.syncMode == AppPreferences.SyncMode.AUDIO_ONLY) {
            modeAudioOnly.isChecked = true
        } else {
            modeChannelFirst.isChecked = true
        }
        modeAudioOnly.setOnCheckedChangeListener { _, checked ->
            if (checked) prefs.syncMode = AppPreferences.SyncMode.AUDIO_ONLY
        }
        modeChannelFirst.setOnCheckedChangeListener { _, checked ->
            if (checked) prefs.syncMode = AppPreferences.SyncMode.CHANNEL_UNTIL_SYNCED
        }

        // زر "زامن الآن" + حالة المزامنة.
        syncStatusView = view.findViewById(R.id.sync_status)
        syncButton = view.findViewById<Button>(R.id.btn_sync_now)
        syncButton?.setOnClickListener { syncNow() }
        refreshSyncStatus()

        // عرض القنوات الموجودة في التخزين عند فتح التبويب لأول مرة.
        scanStorage()
    }

    override fun onDestroyView() {
        statusHandler.removeCallbacks(statusPoller)
        syncStatusView = null
        syncButton = null
        super.onDestroyView()
    }

    /** اختيار قناة من القائمة — اختيار فقط، بلا تشغيل وبلا مزامنة. */
    private fun selectChannel(channel: AudioChannel) {
        selectedChannel = channel
        adapter?.setSelected(channel)
        audioService?.selectChannel(channel)
        refreshSyncStatus()
    }

    /** ضغطة "زامن الآن": تبدأ المزامنة التلقائية للقناة المختارة. */
    private fun syncNow() {
        val channel = selectedChannel
        if (channel == null) {
            Toast.makeText(requireContext(), R.string.select_channel_first, Toast.LENGTH_SHORT).show()
            return
        }
        audioService?.syncNow()
        refreshSyncStatus()
        statusHandler.postDelayed(statusPoller, 500)
    }

    private fun refreshSyncStatus() {
        val state = audioService?.syncState ?: AudioChannelService.SyncState.IDLE
        syncStatusView?.text = when (state) {
            AudioChannelService.SyncState.IDLE -> getString(R.string.sync_not_started)
            AudioChannelService.SyncState.SYNCING -> getString(R.string.syncing)
            AudioChannelService.SyncState.SYNCED -> getString(R.string.sync_done)
            AudioChannelService.SyncState.FAILED -> getString(R.string.sync_failed)
        }
        syncButton?.isEnabled = selectedChannel != null &&
            state != AudioChannelService.SyncState.SYNCING
    }

    private fun pickPlaylistFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("audio/*", "application/x-mpegurl", "text/plain"),
            )
        }
        startActivityForResult(intent, REQUEST_PICK_FILE)
    }

    @Deprecated("استخدام منتقي الملفات الكلاسيكي لبساطة الكود")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICK_FILE || resultCode != Activity.RESULT_OK) return
        val uri: Uri = data?.data ?: return
        val loaded = scanner.loadFromUri(uri)
        if (loaded.isEmpty()) {
            Toast.makeText(requireContext(), R.string.no_channels_found, Toast.LENGTH_SHORT).show()
        } else {
            addChannels(loaded)
        }
    }

    private fun loadFromUrl(url: String) {
        if (url.isBlank()) {
            Toast.makeText(requireContext(), R.string.enter_url_first, Toast.LENGTH_SHORT).show()
            return
        }
        if (url.endsWith(".m3u", ignoreCase = true) || url.endsWith(".m3u8", ignoreCase = true)) {
            // قائمة تشغيل من رابط — تُحمَّل في خيط خلفي بسيط.
            Thread {
                val text = runCatching { java.net.URL(url).readText() }.getOrNull()
                activity?.runOnUiThread {
                    if (text == null) {
                        Toast.makeText(requireContext(), R.string.url_load_failed, Toast.LENGTH_SHORT).show()
                    } else {
                        addChannels(PlaylistParser.parse(text, AudioChannel.ChannelKind.URL))
                    }
                }
            }.start()
        } else {
            // ملف صوتي مباشر من رابط.
            addChannels(
                listOf(
                    AudioChannel(
                        id = "url_${System.currentTimeMillis()}",
                        name = url.substringAfterLast("/"),
                        source = url,
                        kind = AudioChannel.ChannelKind.URL,
                    ),
                ),
            )
        }
    }

    private fun scanStorage() {
        val files = scanner.findPlaylistFiles()
        val loaded = files.flatMap { scanner.loadFromFile(it) }.take(PlaylistParser.MAX_CHANNELS)
        if (loaded.isNotEmpty()) addChannels(loaded)
    }

    private fun addChannels(newChannels: List<AudioChannel>) {
        val existingIds = channels.map { it.source }.toSet()
        val fresh = newChannels.filter { it.source !in existingIds }
        channels += fresh
        audioService?.let { it.loadedChannels = channels }
        adapter?.notifyDataSetChanged()
        if (fresh.isEmpty()) {
            Toast.makeText(requireContext(), R.string.no_channels_found, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val REQUEST_PICK_FILE = 1001
    }
}
