package com.zhe.tv.service

import android.content.Context
import android.media.AudioManager

/**
 * كتم صوت التلفزيون أثناء تشغيل القناة العربية، وإعادته بعدها.
 *
 * الفكرة (مثل النسخة الأصلية): عند تشغيل التعليق العربي لا نريد سماع
 * التعليق الأجنبي تحته، فنكتم صوت التلفزيون (STREAM_MUSIC) ونحفظ
 * مستوى الصوت السابق، وعند الإيقاف نعيد المستوى كما كان.
 *
 * يحتاج صلاحية MODIFY_AUDIO_SETTINGS (مُعلنة في الـ Manifest).
 */
class QuietSync(context: Context) {

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var savedVolume: Int? = null
    private var muted = false

    /** يكتم صوت التلفزيون ويحفظ المستوى الحالي. */
    fun muteTvAudio() {
        if (muted) return
        savedVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        muted = true
    }

    /** يعيد صوت التلفزيون إلى المستوى المحفوظ. */
    fun restoreTvAudio() {
        if (!muted) return
        val volume = savedVolume ?: return
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
        savedVolume = null
        muted = false
    }

    val isMuted: Boolean
        get() = muted
}
