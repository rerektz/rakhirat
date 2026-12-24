package com.rakhirat

import java.util.Calendar

data class AyatItem(val arab: String, val arti: String, val sumber: String)

/** Ayat pilihan bertema sholat/sabar/syukur — disimpan lokal, berganti tiap hari tanpa internet. */
object Ayat {
    val daftar: List<AyatItem> = listOf(
        AyatItem(
            "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ ۚ وَإِنَّهَا لَكَبِيرَةٌ إِلَّا عَلَى الْخَاشِعِينَ",
            "Dan mohonlah pertolongan (kepada Allah) dengan sabar dan sholat. Dan (sholat) itu sungguh berat, kecuali bagi orang-orang yang khusyuk.",
            "QS. Al-Baqarah: 45"
        ),
        AyatItem(
            "يَا أَيُّهَا الَّذِينَ آمَنُوا اسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ ۚ إِنَّ اللَّهَ مَعَ الصَّابِرِينَ",
            "Wahai orang-orang yang beriman! Mohonlah pertolongan (kepada Allah) dengan sabar dan sholat. Sungguh, Allah beserta orang-orang yang sabar.",
            "QS. Al-Baqarah: 153"
        ),
        AyatItem(
            "حَافِظُوا عَلَى الصَّلَوَاتِ وَالصَّلَاةِ الْوُسْطَىٰ وَقُومُوا لِلَّهِ قَانِتِينَ",
            "Peliharalah semua sholat dan sholat wustha. Dan laksanakanlah (sholat) karena Allah dengan khusyuk.",
            "QS. Al-Baqarah: 238"
        ),
        AyatItem(
            "قَدْ أَفْلَحَ الْمُؤْمِنُونَ ۝ الَّذِينَ هُمْ فِي صَلَاتِهِمْ خَاشِعُونَ",
            "Sungguh beruntung orang-orang yang beriman, (yaitu) orang-orang yang khusyuk dalam sholatnya.",
            "QS. Al-Mu'minun: 1–2"
        ),
        AyatItem(
            "اتْلُ مَا أُوحِيَ إِلَيْكَ مِنَ الْكِتَابِ وَأَقِمِ الصَّلَاةَ ۖ إِنَّ الصَّلَاةَ تَنْهَىٰ عَنِ الْفَحْشَاءِ وَالْمُنكَرِ",
            "Bacalah Kitab (Al-Qur'an) yang telah diwahyukan kepadamu dan laksanakanlah sholat. Sesungguhnya sholat itu mencegah dari (perbuatan) keji dan mungkar.",
            "QS. Al-Ankabut: 45"
        ),
        AyatItem(
            "الَّذِينَ آمَنُوا وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ اللَّهِ ۗ أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
            "Orang-orang yang beriman dan hati mereka menjadi tenteram dengan mengingat Allah. Ingatlah, hanya dengan mengingat Allah hati menjadi tenteram.",
            "QS. Ar-Ra'd: 28"
        ),
        AyatItem(
            "لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ ۖ وَلَئِن كَفَرْتُمْ إِنَّ عَذَابِي لَشَدِيدٌ",
            "Sungguh, jika kamu bersyukur, niscaya Aku akan menambah (nikmat) kepadamu, tetapi jika kamu mengingkari (nikmat-Ku), maka sesungguhnya azab-Ku sangat pedih.",
            "QS. Ibrahim: 7"
        ),
        AyatItem(
            "فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا",
            "Maka sesungguhnya bersama kesulitan ada kemudahan. Sesungguhnya bersama kesulitan ada kemudahan.",
            "QS. Al-Insyirah: 5–6"
        ),
        AyatItem(
            "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا",
            "Allah tidak membebani seseorang melainkan sesuai dengan kesanggupannya.",
            "QS. Al-Baqarah: 286"
        )
    )

    /** Ayat hari ini: deterministik dari hari ke-N setahun, jadi sama sepanjang hari dan ganti tengah malam. */
    fun hariIni(now: Long = System.currentTimeMillis()): AyatItem {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        return daftar[c.get(Calendar.DAY_OF_YEAR) % daftar.size]
    }

    fun indeksHariIni(now: Long = System.currentTimeMillis()): Int {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        return c.get(Calendar.DAY_OF_YEAR) % daftar.size
    }
}
