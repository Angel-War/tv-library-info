package com.zhe.tv.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * مشغّل القناة الصوتية العربية (ExoPlayer).
 *
 * يعمل بطريقتين:
 * 1. قناة من ملف/رابط: يُشغَّل الصوت مباشرة، مع تطبيق تأخير التايم شيفت
 *    كإزاحة بداية (seek) إذا كان المصدر قابلاً للبحث فيه.
 * 2. بث مباشر مُزامَن: تُغذّى عينات PCM المُلتقَطة بعد مزامنتها عبر
 *    [com.zhe.tv.capture.AudioMatcher] — هذه الحالة يديرها
 *    [com.zhe.tv.service.AudioChannelService]، لا هذا الكلاس.
 *
 * دورة الحياة: أنشئه مرة واحدة في الخدمة، واستدعِ [release] عند إيقافها.
 */
class ChannelPlayer(context: Context) {

    private val player: ExoPlayer = ExoPlayer.Builder(context).build()

    /** القناة التي تُشغَّل الآن، أو null إذا لم يبدأ التشغيل. */
    var currentChannel: AudioChannel? = null
        private set

    val isPlaying: Boolean
        get() = player.isPlaying

    fun setVolume(volume01: Float) {
        player.volume = volume01.coerceIn(0f, 1f)
    }

    /**
     * يشغّل قناة صوتية. [delaySeconds] هو تأخير التايم شيفت: إذا كان
     * المصدر ملفاً، نبدأ من موضع = التأخير؛ أما الروابط الحية فلا يمكن
     * البحث فيها، فيُطبَّق التأخير على التقاط البث لا هنا.
     */
    fun play(channel: AudioChannel, delaySeconds: Int = 0) {
        currentChannel = channel
        val uri = if (channel.kind == AudioChannel.ChannelKind.URL) {
            Uri.parse(channel.source)
        } else if (channel.source.startsWith("content://") || channel.source.startsWith("file://")) {
            Uri.parse(channel.source)
        } else {
            // مسار ملف عادي مثل /sdcard/Download/… — يحوَّل إلى file:// Uri.
            Uri.fromFile(java.io.File(channel.source))
        }
        val item = MediaItem.fromUri(uri)
        player.setMediaItem(item)
        player.prepare()
        if (delaySeconds > 0 && channel.kind == AudioChannel.ChannelKind.FILE) {
            player.seekTo(delaySeconds * 1000L)
        }
        player.play()
    }

    fun pause() = player.pause()

    fun resume() = player.play()

    fun stop() {
        player.stop()
        currentChannel = null
    }

    fun addListener(listener: Player.Listener) = player.addListener(listener)

    fun release() = player.release()
}
