package com.zhe.tv

/**
 * غلاف JNI للمكتبة الأصلية `libzhe_dvb.so` (مكتبة DVB الخاصة بالريسيفر).
 *
 * مهم: أسماء الدوال هنا يجب أن تبقى مطابقة تماماً لأسماء الرموز المُصدَّرة
 * من المكتبة (Java_com_zhe_tv_DvbNative_*)، وإلا لن يجد JNI الدوال.
 * الكلاس في الحزمة `com.zhe.tv` لهذا السبب بالذات.
 *
 * المكتبة نفسها منسوخة كما هي من النسخة الأصلية تحت
 * `app/src/main/jniLibs/` (arm64-v8a و armeabi-v7a) — لا تُفكَّك ولا تُعاد
 * كتابتها. التقاط DVB خاص بعتاد الريسيفر ويحتاج تجربة على جهازك:
 * يفتح `/dev/dvb0.dvr6` و `/dev/dvb0.demux6`.
 *
 * لا يوجد في هذه النسخة النظيفة أي فحص توقيع (signer check) — النسخة
 * المسترجعة كانت تحتوي واحداً يمنع تشغيل أي بناء جديد موقَّع بمفتاح
 * مختلف، وهنا أُزيل عمداً لأن هذه نسخة جديدة بمفتاح توقيع جديد.
 */
class DvbNative {

    companion object {
        init {
            System.loadLibrary("zhe_dvb")
        }
    }

    /** يفتح جهاز التسجيل DVR ويعيد واصف ملف (fd) أو قيمة سالبة عند الفشل. */
    external fun openDvr(path: String): Int

    /** يفتح مرشّح demux ويعيد واصف ملف أو قيمة سالبة عند الفشل. */
    external fun openFilter(path: String): Int

    /** يقرأ بايتات من واصف الملف إلى المصفوفة، ويعيد عدد البايتات المقروءة. */
    external fun readFd(fd: Int, buffer: ByteArray, length: Int): Int

    /** يوقف المرشّح ويغلق واصف الملف. */
    external fun stopFilter(fd: Int)

    /** يغلق واصف ملف مفتوح. */
    external fun closeFd(fd: Int): Int
}
