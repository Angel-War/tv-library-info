package com.zhe.tv.audio

import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File

/**
 * يبحث عن ملفات قوائم التشغيل والصوت في أماكنها المعتادة (مثل الأصل):
 * `/sdcard/Download` و `/storage` و `/mnt/media_rw` (منها الفلاشة USB).
 *
 * يفحص فقط الملفات حتى 2 ميجابايت، ويعيد حتى 500 قناة.
 * القراءة من التخزين الخارجي تحتاج صلاحية READ_EXTERNAL_STORAGE
 * (مُعلنة في الـ Manifest) وموافقة المستخدم وقت التشغيل.
 */
class PlaylistScanner(private val context: Context) {

    /** كل ملفات القوائم/الصوت التي وُجدت في أماكن البحث. */
    fun findPlaylistFiles(): List<File> {
        val roots = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStorageDirectory(),
            File("/storage"),
            File("/mnt/media_rw"),
        )
        val found = mutableListOf<File>()
        for (root in roots) {
            collectPlaylists(root, found, depth = 0)
            if (found.size >= PlaylistParser.MAX_CHANNELS) break
        }
        return found.distinctBy { it.absolutePath }
    }

    private fun collectPlaylists(dir: File, out: MutableList<File>, depth: Int) {
        if (depth > 2 || !dir.isDirectory || !dir.canRead()) return
        val files = dir.listFiles() ?: return
        for (file in files) {
            when {
                file.isDirectory -> collectPlaylists(file, out, depth + 1)
                file.isPlaylistOrAudio() && file.length() <= PlaylistParser.MAX_FILE_BYTES -> {
                    out += file
                }
            }
        }
    }

    private fun File.isPlaylistOrAudio(): Boolean {
        val name = name.lowercase()
        return name.endsWith(".m3u") || name.endsWith(".m3u8") ||
            name.endsWith(".cfg") || name.endsWith(".txt") ||
            name.endsWith(".mp3") || name.endsWith(".aac") ||
            name.endsWith(".ogg") || name.endsWith(".wav") ||
            name.endsWith(".flac")
    }

    /** يقرأ ملف قائمة تشغيل ويعيد قنواته. */
    fun loadFromFile(file: File): List<AudioChannel> {
        if (!file.exists() || file.length() > PlaylistParser.MAX_FILE_BYTES) return emptyList()
        val text = file.readText(Charsets.UTF_8)
        return PlaylistParser.parse(text, AudioChannel.ChannelKind.FILE)
    }

    /** يقرأ قائمة تشغيل من Uri اختاره المستخدم (منتقي الملفات). */
    fun loadFromUri(uri: Uri): List<AudioChannel> {
        val text = context.contentResolver.openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)?.readText() ?: return emptyList()
        return PlaylistParser.parse(text, AudioChannel.ChannelKind.FILE)
    }
}
