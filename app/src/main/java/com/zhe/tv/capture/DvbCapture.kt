package com.zhe.tv.capture

import com.zhe.tv.DvbNative
import java.io.File

/**
 * التقاط صوت البث المباشر من الريسيفر عبر DVB (المسار الأول).
 *
 * يعمل فقط على ريسيفر/جهاز فيه واجهة DVB حقيقية (`/dev/dvb0.dvr6` و
 * `/dev/dvb0.demux6`) ومكتبة `libzhe_dvb.so` — وهي منسوخة كما هي من
 * النسخة الأصلية تحت `jniLibs/`. على أي جهاز آخر سيفشل الفتح ويعيد
 * خطأ، وعندها يجب استخدام مسار ADB ([AdbAudioCapture]).
 *
 * تدفق العمل:
 * 1. [open] يفتح DVR والمرشّح.
 * 2. [readChunk] تقرأ كتلة بايتات (بث النقل TS) من DVR.
 * 3. [close] توقف المرشّح وتغلق الواصفات.
 *
 * ملاحظة: قراءة الصوت من بث TS تحتاج فكّ حزم PES واستخراج تراك الصوت —
 * هذه النسخة النظيفة تعيد البايتات الخام إلى المتصل وتترك فكّ الحزم
 * لطبقة المزامنة/التشغيل، لأن صيغة البث تختلف بين الريسيفرات.
 */
class DvbCapture {

    private val native = DvbNative()
    private var dvrFd: Int = -1
    private var filterFd: Int = -1

    val isOpen: Boolean
        get() = dvrFd >= 0

    /** يفتح أجهزة DVB. يعيد true إذا نجح الفتح. */
    fun open(): Boolean {
        if (!File(DVR_DEVICE).exists() && !File(DEMUX_DEVICE).exists()) {
            return false
        }
        dvrFd = runCatching { native.openDvr(DVR_DEVICE) }.getOrDefault(-1)
        filterFd = runCatching { native.openFilter(DEMUX_DEVICE) }.getOrDefault(-1)
        if (dvrFd < 0) {
            close()
            return false
        }
        return true
    }

    /** تقرأ كتلة بايتات من DVR (قد تعيد مصفوفة أصغر من المطلوب). */
    fun readChunk(maxBytes: Int = 188 * 1024): ByteArray {
        if (dvrFd < 0) return ByteArray(0)
        val buffer = ByteArray(maxBytes)
        val read = runCatching { native.readFd(dvrFd, buffer, maxBytes) }.getOrDefault(-1)
        if (read <= 0) return ByteArray(0)
        return buffer.copyOf(read)
    }

    fun close() {
        if (filterFd >= 0) runCatching { native.stopFilter(filterFd) }
        if (dvrFd >= 0) runCatching { native.closeFd(dvrFd) }
        filterFd = -1
        dvrFd = -1
    }

    companion object {
        const val DVR_DEVICE = "/dev/dvb0.dvr6"
        const val DEMUX_DEVICE = "/dev/dvb0.demux6"
    }
}
