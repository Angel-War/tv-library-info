package com.zhe.tv.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.zhe.tv.MainActivity
import com.zhe.tv.R
import com.zhe.tv.audio.AudioChannel
import com.zhe.tv.audio.ChannelPlayer
import com.zhe.tv.audio.DelayController
import com.zhe.tv.capture.AdbAudioCapture
import com.zhe.tv.capture.AudioMatcher
import com.zhe.tv.capture.DvbCapture
import com.zhe.tv.capture.UploadedAudioEnvelope
import com.zhe.tv.util.AppPreferences
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * خدمة تشغيل القناة الصوتية العربية في الخلفية (foreground service).
 *
 * المزامنة هنا **شبه تلقائية فقط — مثل النسخة الأصلية بالظبط**،
 * وليست تلقائية أبداً عند فتح قناة:
 *
 * 1. المستخدم يفتح لوحة القنوات بضغطتين على زر AUDIO الأحمر في الريموت
 *    (أو من التطبيق نفسه)، ويختار قناة صوتية عربية.
 * 2. اختيار القناة لا يشغّل شيئاً — فقط يحددها. صوت القناة الأصلي
 *    يستمر، والصوت العربي متوقف.
 * 3. المستخدم يضغط "زامن الآن" ([syncNow])، عندها فقط يبدأ العمل
 *    التلقائي: التقاط صوت البث المباشر، مقارنة الصوت المرفوع به،
 *    حساب فرق التوقيت، ضبط تأخير الفيديو (0–60 ثانية)، وكتم صوت
 *    القناة — حتى تظهر "تمت المزامنة ✓".
 * 4. عند تغيير القناة ([onLiveChannelChanged] أو اختيار قناة أخرى):
 *    يعود صوت القناة، ويتوقف الصوت العربي، ويجب المزامنة من جديد.
 *
 * وضعا المزامنة (من النسخة الأصلية):
 * - AUDIO_ONLY "الصوتية فقط": تُكتم القناة فور بدء المزامنة.
 * - CHANNEL_UNTIL_SYNCED "صوت القناة حتى تنجح المزامنة ثم الصوتية":
 *   يبقى صوت القناة حتى تنجح المزامنة، ثم تُكتم وتُشغَّل الصوتية.
 */
class AudioChannelService : Service() {

    /** حالات المزامنة — تُعرض في اللوحة. */
    enum class SyncState { IDLE, SYNCING, SYNCED, FAILED }

    private lateinit var prefs: AppPreferences
    private lateinit var player: ChannelPlayer
    private lateinit var quietSync: QuietSync
    private val delayController = DelayController()
    private val scope = CoroutineScope(Dispatchers.Default + Job())

    private var dvbCapture: DvbCapture? = null
    private var adbCapture: AdbAudioCapture? = null

    /** القناة المختارة حالياً (اختيارها وحده لا يشغّل شيئاً). */
    var currentChannel: AudioChannel? = null
        private set

    /** حالة المزامنة الحالية. */
    var syncState: SyncState = SyncState.IDLE
        private set

    /** آخر نتيجة مزامنة (الإزاحة والثقة) — تُحفظ لإعادة التشغيل دون مطابقة. */
    var lastSync: AudioMatcher.SyncResult? = null
        private set

    /** قائمة القنوات المحمّلة (لاختصارات الريموت F1 + رقم). */
    var loadedChannels: List<AudioChannel> = emptyList()

    private val binder = LocalBinder()

    inner class LocalBinder : Binder() {
        fun service(): AudioChannelService = this@AudioChannelService
    }

    override fun onCreate() {
        super.onCreate()
        prefs = AppPreferences(this)
        player = ChannelPlayer(this)
        quietSync = QuietSync(this)
        delayController.delaySeconds = prefs.videoDelaySeconds
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        when (intent?.action) {
            ACTION_TOGGLE_PLAYBACK -> togglePlayback()
            ACTION_SELECT_CHANNEL -> {
                val number = intent.getIntExtra(EXTRA_CHANNEL_NUMBER, 0)
                selectChannelByNumber(number)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    // ------------------------------------------------------------------
    // اختيار القناة — لا يشغّل شيئاً ولا يزامن تلقائياً.
    // ------------------------------------------------------------------

    /**
     * يختار قناة صوتية عربية من اللوحة. اختيار القناة يوقف أي تشغيل
     * سابق ويعيد صوت القناة الأصلي؛ المزامنة لا تبدأ إلا بضغطة
     * "زامن الآن".
     */
    fun selectChannel(channel: AudioChannel) {
        onLiveChannelChanged()
        currentChannel = channel
        prefs.lastChannelId = channel.id
        syncState = SyncState.IDLE
    }

    /** اختيار قناة برقمها من اختصار الريموت (F1 + رقم) — اختيار فقط، بلا مزامنة. */
    fun selectChannelByNumber(number: Int) {
        val channel = loadedChannels.getOrNull(number - 1) ?: return
        selectChannel(channel)
    }

    // ------------------------------------------------------------------
    // المزامنة — تبدأ فقط بضغطة "زامن الآن".
    // ------------------------------------------------------------------

    /**
     * يبدأ المزامنة للقناة المختارة: التقاط صوت البث، مطابقة الصوت
     * المرفوع، حساب فرق التوقيت، ضبط تأخير الفيديو، وكتم صوت القناة
     * حسب الوضع — حتى "تمت المزامنة ✓".
     * لا تفعل شيئاً إذا لم تكن هناك قناة مختارة.
     */
    fun syncNow() {
        val channel = currentChannel ?: return
        if (syncState == SyncState.SYNCING) return
        syncState = SyncState.SYNCING
        val mode = prefs.syncMode
        if (mode == AppPreferences.SyncMode.AUDIO_ONLY) {
            // "الصوتية فقط": تُكتم القناة فوراً عند بدء المزامنة.
            quietSync.muteTvAudio()
        }
        startCapture()
        scope.launch {
            val result = runSyncMatching(channel)
            if (result != null && result.confidence >= MIN_SYNC_CONFIDENCE) {
                // نجحت المزامنة: اضبط تأخير الفيديو بالإزاحة المحسوبة.
                val totalDelay = (prefs.videoDelaySeconds + result.lagSeconds)
                    .toInt().coerceIn(0, AppPreferences.MAX_DELAY_SECONDS)
                delayController.delaySeconds = totalDelay
                prefs.videoDelaySeconds = totalDelay
                lastSync = result
                if (mode == AppPreferences.SyncMode.CHANNEL_UNTIL_SYNCED) {
                    // "صوت القناة حتى تنجح المزامنة ثم الصوتية": اكتم الآن.
                    quietSync.muteTvAudio()
                }
                player.setVolume(prefs.channelVolume / 100f)
                player.play(channel, totalDelay)
                syncState = SyncState.SYNCED
            } else {
                // فشلت المزامنة: أعد صوت القناة ولا تشغّل الصوتية.
                quietSync.restoreTvAudio()
                stopCapture()
                syncState = SyncState.FAILED
            }
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }

    /**
     * المطابقة التلقائية: يلتقط صوت البث المباشر، يقارنه بالصوت
     * المرفوع، ويعيد فرق التوقيت والثقة — أو null إذا تعذّرت المقارنة
     * (لا يوجد صوت بث، أو تعذّر فكّ الملف المرفوع).
     */
    private suspend fun runSyncMatching(channel: AudioChannel): AudioMatcher.SyncResult? {
        // أعطِ الالتقاط ثانيتين ليجمع بصمة من صوت البث.
        withContext(Dispatchers.IO) { Thread.sleep(2000) }
        val live = liveEnvelope
        if (live.isEmpty()) return null
        val uploadedEnvelope = uploadedEnvelopeFor(channel) ?: return null
        return AudioMatcher.findLagSeconds(uploadedEnvelope, live)
    }

    /** بصمة الصوت المرفوع — من ملف محلي فقط؛ روابط URL تعتمد على التأخير اليدوي. */
    private fun uploadedEnvelopeFor(channel: AudioChannel): FloatArray? {
        if (channel.kind != AudioChannel.ChannelKind.FILE) return null
        val file = File(channel.source)
        val envelope = UploadedAudioEnvelope.fromFile(file)
        return if (envelope.isEmpty()) null else envelope
    }

    // ------------------------------------------------------------------
    // تغيير القناة وإيقاف التشغيل.
    // ------------------------------------------------------------------

    /**
     * يُستدعى عند تغيير قناة البث المباشر (أو اختيار قناة أخرى):
     * يعود صوت القناة، ويتوقف الصوت العربي، وتُلغى المزامنة —
     * ويجب المزامنة من جديد بضغطة "زامن الآن".
     */
    fun onLiveChannelChanged() {
        player.stop()
        quietSync.restoreTvAudio()
        stopCapture()
        syncState = SyncState.IDLE
        lastSync = null
    }

    /** يوقف التشغيل ويعيد صوت القناة. */
    fun stopPlayback() {
        onLiveChannelChanged()
        currentChannel = null
    }

    /**
     * زر AUDIO الأحمر (ضغطة واحدة): يبدّل بين الصوتية والقناة
     * **للقناة المتزامنة أصلاً فقط** — إيقاف ثم إعادة تشغيل بالمزامنة
     * المحفوظة دون مطابقة جديدة. إن لم تكن هناك مزامنة ناجحة، لا يفعل
     * شيئاً (المزامنة تتم من اللوحة فقط).
     */
    fun togglePlayback() {
        val channel = currentChannel
        val sync = lastSync
        when {
            syncState == SyncState.SYNCED -> {
                player.stop()
                quietSync.restoreTvAudio()
                syncState = SyncState.IDLE
            }
            channel != null && sync != null && sync.confidence >= MIN_SYNC_CONFIDENCE -> {
                quietSync.muteTvAudio()
                player.setVolume(prefs.channelVolume / 100f)
                player.play(channel, delayController.delaySeconds)
                syncState = SyncState.SYNCED
            }
            else -> {
                // لا توجد مزامنة — افتح اللوحة من الريموت بضغطتين، لا من هنا.
            }
        }
    }

    fun pauseChannel() = player.pause()

    fun resumeChannel() = player.resume()

    // ------------------------------------------------------------------
    // الالتقاط والإشعارات.
    // ------------------------------------------------------------------

    private fun startCapture() {
        stopCapture()
        when (prefs.captureMode) {
            AppPreferences.CaptureMode.DVB -> {
                val dvb = DvbCapture()
                if (dvb.open()) {
                    dvbCapture = dvb
                } else {
                    // لا يوجد DVB على هذا الجهاز — نرجع إلى ADB.
                    startAdbCapture()
                }
            }
            AppPreferences.CaptureMode.ADB -> startAdbCapture()
        }
    }

    private fun startAdbCapture() {
        val capture = AdbAudioCapture(delayController.delaySeconds) { pcm ->
            liveEnvelope = AudioMatcher.envelopeFromPcm(pcm)
        }
        if (capture.start()) adbCapture = capture
    }

    private fun stopCapture() {
        adbCapture?.stop()
        adbCapture = null
        dvbCapture?.close()
        dvbCapture = null
    }

    @Volatile
    private var liveEnvelope: FloatArray = FloatArray(0)

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = when (syncState) {
            SyncState.SYNCED -> getString(R.string.sync_done)
            SyncState.SYNCING -> getString(R.string.syncing)
            else -> currentChannel?.name ?: getString(R.string.service_idle)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        stopPlayback()
        player.release()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "angelwar_audio_channel"
        const val NOTIFICATION_ID = 1
        /** أقل ثقة مقبولة لاعتبار المزامنة ناجحة. */
        const val MIN_SYNC_CONFIDENCE = 0.3f
        const val ACTION_TOGGLE_PLAYBACK = "com.zhe.tv.action.TOGGLE_PLAYBACK"
        const val ACTION_SELECT_CHANNEL = "com.zhe.tv.action.SELECT_CHANNEL"
        const val EXTRA_CHANNEL_NUMBER = "channel_number"
    }
}
