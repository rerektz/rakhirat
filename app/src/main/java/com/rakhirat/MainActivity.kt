package com.rakhirat

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

class MainActivity : Activity(), SensorEventListener {
    // Gaya A Bersih Hijau (pilihan user): putih + zamrud #047857, Manrope semua — tanpa serif, tanpa emas.
    private val bg = Color.parseColor("#FFFFFF")
    private val ink = Color.parseColor("#111827"); private val sub = Color.parseColor("#6B7280")
    private val accent = Color.parseColor("#6B7280"); private val gold = Color.parseColor("#047857")
    private val heroGold = Color.parseColor("#6EE7B7"); private val heroInk = Color.parseColor("#FFFFFF")

    private lateinit var list: LinearLayout
    private lateinit var heroName: TextView; private lateinit var heroTime: TextView
    private lateinit var heroCount: TextView; private lateinit var status: TextView
    private lateinit var compass: CompassView; private lateinit var qiblaInfo: TextView; private lateinit var qiblaHint: TextView
    private lateinit var jadwalPage: LinearLayout; private lateinit var kiblatPage: LinearLayout
    private lateinit var navJadwal: TextView; private lateinit var navKiblat: TextView
    private lateinit var navJadwalIcon: ImageView; private lateinit var navKiblatIcon: ImageView
    private val navIdle = Color.parseColor("#9CA3AF")
    private val tfDisplay by lazy { resources.getFont(R.font.manrope_light) } // angka hero & jam baris: ringan, lapang
    private lateinit var navJadwalItem: LinearLayout
    private lateinit var navKiblatItem: LinearLayout
    private fun navPillBg() = GradientDrawable().apply {
        cornerRadius = 18 * resources.displayMetrics.density; setColor(Color.parseColor("#ECFDF5"))
    }
    private lateinit var ayatArab: TextView; private lateinit var ayatArti: TextView; private lateinit var ayatSumber: TextView
    private var ayatKey = ""
    private lateinit var ayatPage: LinearLayout
    private lateinit var navAyat: TextView; private lateinit var navAyatIcon: ImageView; private lateinit var navAyatItem: LinearLayout
    private var ayatIdx = Ayat.indeksHariIni()
    private lateinit var kalPage: LinearLayout; private lateinit var tasbihPage: LinearLayout
    private lateinit var navKal: TextView; private lateinit var navKalIcon: ImageView; private lateinit var navKalItem: LinearLayout
    private lateinit var navTasbih: TextView; private lateinit var navTasbihIcon: ImageView; private lateinit var navTasbihItem: LinearLayout
    private lateinit var kalHijri: TextView; private lateinit var kalMasehi: TextView; private lateinit var kalEvent: TextView
    private lateinit var kalGrid: LinearLayout; private lateinit var kalPrev: TextView; private lateinit var kalNext: TextView
    private var kalYear = Hijri.hariIni().tahun; private var kalMonth = Hijri.hariIni().bulan
    private lateinit var tasbihCount: TextView; private lateinit var tasbihTarget: TextView; private lateinit var tasbihDots: LinearLayout
    private var tasbihN = 0; private var tasbihTargetN = 33
    private var showKiblat = false; private var resumed = false
    private lateinit var dateTv: TextView
    private var lat = -6.2088; private var lon = 106.8456 // fallback Jakarta
    private var qibla = Prayer.qiblaBearing(lat, lon)
    private val handler = Handler(Looper.getMainLooper())
    private var accel: FloatArray? = null; private var magnet: FloatArray? = null
    private val rotMatrix = FloatArray(9); private val orientValues = FloatArray(3) // dipakai ulang: event sensor ~50Hz
    private var smoothAzimuth: Double? = null
    private var timesCache: Map<String, String> = emptyMap()
    private var fetching = false
    private var lastFetchAt = 0L
    private var dirtyLoc = false // lokasi berubah di tengah fetch: ulangi sekali selesai
    private var compassBad = false
    private var lastHint = ""

    private fun box(color: Int, radiusDp: Float): GradientDrawable {
        val d = resources.displayMetrics.density
        return GradientDrawable().apply { setColor(color); cornerRadius = radiusDp * d }
    }
    // Font lokal (res/font): Marcellus display + Manrope body. Bold = file Manrope-Bold asli, bukan faux-bold Roboto.
    private val tfRegular by lazy { resources.getFont(R.font.manrope_regular) }
    private val tfMedium by lazy { resources.getFont(R.font.manrope_medium) }
    private val tfBold by lazy { resources.getFont(R.font.manrope_bold) }
    private val tfLight by lazy { resources.getFont(R.font.manrope_light) }


    /** Bola cahaya lembut di belakang kartu: gradien radial ke transparan, memberi kedalaman kaca tanpa blur mahal. */
    private fun orb(alphaColor: Int, sizeDp: Int, gravity: Int, marginTop: Int = 0, marginEnd: Int = 0): View =
        View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; gradientType = GradientDrawable.RADIAL_GRADIENT
                colors = intArrayOf(alphaColor, Color.TRANSPARENT)
            }
            val d = resources.displayMetrics.density; val s = (sizeDp * d).toInt()
            layoutParams = FrameLayout.LayoutParams(s, s).apply {
                this.gravity = gravity; topMargin = (marginTop * d).toInt(); rightMargin = (marginEnd * d).toInt(); leftMargin = (marginEnd * d).toInt()
            }
        }

    /** Kartu putih bersih berbatas rambut tipis — tanpa bayangan tebal, tanpa efek kaca. */
    private fun cardBox(): LinearLayout {
        val d = resources.displayMetrics.density
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(Color.WHITE, 24f).apply { setStroke((1 * d).toInt(), Color.parseColor("#EEF2F0")) }
            elevation = 1 * d
            setPadding((20 * d).toInt(), (22 * d).toInt(), (20 * d).toInt(), (22 * d).toInt())
        }
    }

    private fun tv(size: Int, color: Int = ink, bold: Boolean = false) = TextView(this).apply {
        textSize = size.toFloat(); setTextColor(color); typeface = if (bold) tfBold else tfRegular
    }
    private fun gap(parent: LinearLayout, dp: Int) =
        parent.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, (dp * resources.displayMetrics.density).toInt()) })

    private fun navIcon(res: Int, color: Int) = ImageView(this).apply {
        setImageResource(res)
        setColorFilter(color)
        layoutParams = LinearLayout.LayoutParams((22 * resources.displayMetrics.density).toInt(),
            (22 * resources.displayMetrics.density).toInt())
    }
    private fun navItem(icon: ImageView, label: TextView, onClick: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; isClickable = true
            setOnClickListener { onClick() }
            addView(icon); addView(label)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS), 1)
        // Settings exact-alarm hanya sekali, bukan setiap cold start.
        if (Build.VERSION.SDK_INT >= 31 && !getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()
            && !getSharedPreferences("rakhirat", 0).getBoolean("askedExact", false)) {
            getSharedPreferences("rakhirat", 0).edit().putBoolean("askedExact", true).apply()
            startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        }

        val d = resources.displayMetrics.density; val pad = (20 * d).toInt()
        // Skala modular 12 / 16 / 18 / 24 / display: label mikro 12 letterspaced, isi 16, penekanan 18, wordmark 24, jam 72.
        heroName = tv(12, heroGold).apply { gravity = Gravity.CENTER; letterSpacing = 0.28f; typeface = tfMedium; text = "MEMUAT JADWAL" }
        heroTime = tv(68, heroInk).apply { gravity = Gravity.CENTER; typeface = tfDisplay; includeFontPadding = false; setLineSpacing(0f, 0.95f); text = "--:--" }
        heroCount = tv(15, Color.parseColor("#D1FAE5")).apply { gravity = Gravity.CENTER; typeface = tfRegular }
        status = tv(12, Color.parseColor("#6EE7B7")).apply { gravity = Gravity.CENTER; text = "Memuat jadwal…" }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        // Hero = satu-satunya blok gelap: segmen langsung terbaca dari warna, bukan dari border.
        val hero = cardBox().apply {
            // Minimal: gradien zamrud tenang + satu garis emas rambut; tanpa sheen/frame bertumpuk.
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#065F46"), Color.parseColor("#043C2B"))).apply {
                cornerRadius = 28 * d
            }
            elevation = 4 * d
            setPadding((24 * d).toInt(), (22 * d).toInt(), (24 * d).toInt(), (22 * d).toInt())
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(CrescentView(this@MainActivity).apply {
                    layoutParams = LinearLayout.LayoutParams((20 * d).toInt(), (20 * d).toInt()); contentDescription = null
                })
                addView(View(this@MainActivity).apply { layoutParams = LinearLayout.LayoutParams((8 * d).toInt(), 1) })
                addView(heroName.apply { gravity = Gravity.START })
            })
            gap(this, 4); addView(heroTime.apply { gravity = Gravity.START })
            gap(this, 14)
            addView(View(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(-1, (1 * d).toInt())
                setBackgroundColor(Color.argb(50, 255, 255, 255))
            })
            gap(this, 12)
            addView(heroCount.apply { gravity = Gravity.START })
            gap(this, 4)
            addView(status.apply { gravity = Gravity.START })
        }

        list.background = box(Color.WHITE, 24f).apply { setStroke((1 * d).toInt(), Color.parseColor("#EEF2F0")) }
        list.elevation = 1 * d
        list.setPadding(0, (6 * d).toInt(), 0, (6 * d).toInt())

        compass = CompassView(this).apply {
            contentDescription = "Kompas kiblat"
            val s = (228 * d).toInt(); layoutParams = LinearLayout.LayoutParams(s, s).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
        qiblaHint = tv(17, ink).apply { gravity = Gravity.CENTER; typeface = tfMedium; text = "Tahan HP datar, putar badanmu…" }
        qiblaInfo = tv(12, sub).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.35f) }
        val qiblaCard = cardBox().apply {
            addView(tv(12, sub).apply { text = "ARAH KIBLAT"; gravity = Gravity.CENTER; letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 16); addView(compass); gap(this, 14); addView(qiblaHint); addView(qiblaInfo)
        }

        val refresh = Button(this).apply {
            text = "Perbarui lokasi"; textSize = 15f; typeface = tfMedium; setAllCaps(false)
            letterSpacing = 0.02f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = 28 * d; setColor(Color.parseColor("#047857")) }
            stateListAnimator = null
            elevation = 0f
            minimumHeight = (52 * d).toInt(); contentDescription = "Perbarui lokasi dan jadwal"
            setOnClickListener { if (!fetching) { status.text = "Memuat jadwal…"; locate() } }
        }

        // Ayat hari ini: kartu tenang di bawah tombol, ikut berganti saat tanggal lewat tengah malam.
        ayatArab = tv(19, ink).apply { gravity = Gravity.END; setLineSpacing(10f, 1.35f); textDirection = View.TEXT_DIRECTION_RTL }
        ayatArti = tv(13, sub).apply { setLineSpacing(4f, 1.3f) }
        ayatSumber = tv(12, gold).apply { typeface = tfMedium }
        val ayatCard = cardBox().apply {
            addView(tv(12, sub).apply { text = "AYAT HARI INI"; letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 12); addView(ayatArab); gap(this, 12); addView(ayatArti); gap(this, 8); addView(ayatSumber)
        }
        updateAyat()

        // Dua halaman dalam satu layar: Jadwal (ayat + hero + daftar + tombol) dan Kiblat (dial) — halaman utama jadi pendek.
        jadwalPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(ayatCard); gap(this, 16); addView(hero); gap(this, 16); addView(list); gap(this, 20); addView(refresh)
        }
        kiblatPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE; addView(qiblaCard)
        }
        // Halaman Ayat: pembaca ayat pilihan, bisa geser maju/mundur lewat tombol.
        ayatPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            addView(buildAyatPage())
        }
        kalPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            addView(buildKalenderPage())
        }
        tasbihPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            addView(buildTasbihPage())
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // targetSdk 36 memaksa edge-to-edge: tambah ruang status bar agar konten tak tertutup jam sistem.
            setPadding(pad, pad + (28 * d).toInt(), pad, pad)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(ImageView(this@MainActivity).apply {
                    setImageResource(R.drawable.logo_r); contentDescription = "Logo RCanvas"
                    adjustViewBounds = true
                    layoutParams = LinearLayout.LayoutParams((30 * d).toInt(), (25 * d).toInt())
                })
                addView(View(this@MainActivity).apply { layoutParams = LinearLayout.LayoutParams((10 * d).toInt(), 1) })
                // Logo sudah huruf R: wordmark cukup "Akhirat" — dibaca utuh jadi RAkhirat tanpa dobel R.
                addView(tv(24, ink, true).apply { text = "Akhirat" })
                dateTv = tv(11, sub).apply {
                    text = dateText(); letterSpacing = 0.02f; gravity = Gravity.END; setLineSpacing(2f, 1f)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                }
                addView(dateTv)
            })
            gap(this, 18)
            addView(FrameLayout(this@MainActivity).apply { addView(jadwalPage); addView(kiblatPage); addView(ayatPage); addView(kalPage); addView(tasbihPage) })
            gap(this, 20)
        }
        // Menu bawah: ikon + label, Jadwal | Kiblat | Ayat | Kalender | Tasbih, satu pil lembut menandai tab aktif.
        navJadwalIcon = navIcon(R.drawable.ic_jadwal, ink)
        navKiblatIcon = navIcon(R.drawable.ic_kiblat, navIdle)
        navAyatIcon = navIcon(R.drawable.ic_ayat, navIdle)
        navKalIcon = navIcon(R.drawable.ic_kalender, navIdle)
        navTasbihIcon = navIcon(R.drawable.ic_tasbih, navIdle)
        navJadwal = tv(10, ink).apply {
            text = "Jadwal"; gravity = Gravity.CENTER; typeface = tfBold; isClickable = false; letterSpacing = 0.03f
        }
        navKiblat = tv(10, navIdle).apply {
            text = "Kiblat"; gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navAyat = tv(10, navIdle).apply {
            text = "Ayat"; gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navKal = tv(10, navIdle).apply {
            text = "Kalender"; gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navTasbih = tv(10, navIdle).apply {
            text = "Tasbih"; gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navJadwalItem = navItem(navJadwalIcon, navJadwal) { showPage(0) }
        navKiblatItem = navItem(navKiblatIcon, navKiblat) { showPage(1) }
        navAyatItem = navItem(navAyatIcon, navAyat) { showPage(2) }
        navKalItem = navItem(navKalIcon, navKal) { showPage(3) }
        navTasbihItem = navItem(navTasbihIcon, navTasbih) { showPage(4) }
        val navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = box(Color.WHITE, 0f)
            layoutParams = LinearLayout.LayoutParams(-1, (68 * d).toInt())
            listOf(navJadwalItem, navKiblatItem, navAyatItem, navKalItem, navTasbihItem).forEachIndexed { i, item ->
                val ml = if (i == 0) 8 else 1; val mr = if (i == 4) 8 else 1
                addView(item, LinearLayout.LayoutParams(0, -1, 1f).apply {
                    setMargins((ml * d).toInt(), (8 * d).toInt(), (mr * d).toInt(), (8 * d).toInt())
                })
            }
        }

        // Latar: gradien putih -> hijau sangat tipis, tanpa orb/silau — bersih ala Swiss minimal.
        setContentView(FrameLayout(this).apply {
            addView(View(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(-1, -1)
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.WHITE, Color.parseColor("#F7FAF9")))
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(-1, -1)
                addView(ScrollView(this@MainActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, 0, 1f); addView(root)
                })
                addView(View(this@MainActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, (1 * d).toInt()); setBackgroundColor(Color.parseColor("#EEF2F0"))
                })
                addView(navBar)
            })
        })

        // Halaman awal selalu Jadwal: pil + warna tab aktif harus sama sejak cold start, bukan baru benar setelah diketuk.
        showPage(0)
        timesCache = Prayer.load(this); if (timesCache.isNotEmpty()) render(timesCache)
        locate()
    }

    private fun registerSensors() {
        val sm = getSystemService(SensorManager::class.java)
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    /** Pindah halaman 0=Jadwal, 1=Kiblat, 2=Ayat, 3=Kalender, 4=Tasbih; sensor kompas hanya menyala di halaman Kiblat. */
    private fun showPage(page: Int) {
        showKiblat = page == 1
        jadwalPage.visibility = if (page == 0) View.VISIBLE else View.GONE
        kiblatPage.visibility = if (page == 1) View.VISIBLE else View.GONE
        ayatPage.visibility = if (page == 2) View.VISIBLE else View.GONE
        kalPage.visibility = if (page == 3) View.VISIBLE else View.GONE
        tasbihPage.visibility = if (page == 4) View.VISIBLE else View.GONE
        if (page == 3) renderKalender()
        val active = Color.parseColor("#047857")
        val items = listOf(
            Triple(navJadwal, navJadwalIcon, navJadwalItem), Triple(navKiblat, navKiblatIcon, navKiblatItem),
            Triple(navAyat, navAyatIcon, navAyatItem), Triple(navKal, navKalIcon, navKalItem),
            Triple(navTasbih, navTasbihIcon, navTasbihItem)
        )
        items.forEachIndexed { i, (label, icon, item) ->
            val on = i == page
            label.setTextColor(if (on) active else navIdle)
            label.typeface = if (on) tfBold else tfMedium
            icon.setColorFilter(if (on) active else navIdle)
            item.background = if (on) navPillBg() else null
        }
        val sm = getSystemService(SensorManager::class.java)
        if (showKiblat && resumed) registerSensors() else sm.unregisterListener(this)
    }

    /** Isi halaman Ayat: satu ayat besar + tombol Sebelumnya/Berikutnya + penghitung. */
    private fun buildAyatPage(): LinearLayout {
        val d = resources.displayMetrics.density
        val arab = tv(24, ink).apply { gravity = Gravity.END; setLineSpacing(12f, 1.45f); textDirection = View.TEXT_DIRECTION_RTL }
        val arti = tv(14, sub).apply { setLineSpacing(6f, 1.35f) }
        val sumber = tv(13, gold).apply { typeface = tfMedium }
        val counter = tv(11, navIdle).apply { gravity = Gravity.CENTER; letterSpacing = 0.08f; typeface = tfMedium }
        val card = cardBox().apply {
            addView(tv(12, sub).apply { text = "AYAT PILIHAN"; letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 14); addView(arab); gap(this, 14); addView(arti); gap(this, 10); addView(sumber)
        }
        fun render() {
            val a = Ayat.daftar[ayatIdx]
            arab.text = a.arab; arti.text = "\u201C${a.arti}\u201D"; sumber.text = a.sumber
            counter.text = "${ayatIdx + 1} / ${Ayat.daftar.size}"
        }
        fun pill(text: String, onClick: () -> Unit) = TextView(this).apply {
            this.text = text; textSize = 13f; typeface = tfMedium; setAllCaps(false)
            gravity = Gravity.CENTER; setTextColor(Color.parseColor("#047857"))
            background = GradientDrawable().apply { cornerRadius = 24 * d; setColor(Color.parseColor("#ECFDF5")) }
            isClickable = true; minimumHeight = (46 * d).toInt()
            setOnClickListener { onClick() }
        }
        val prev = pill("Sebelumnya") { ayatIdx = (ayatIdx - 1 + Ayat.daftar.size) % Ayat.daftar.size; render() }
        val next = pill("Berikutnya") { ayatIdx = (ayatIdx + 1) % Ayat.daftar.size; render() }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(prev, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(0, 0, (5 * d).toInt(), 0) })
            addView(next, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins((5 * d).toInt(), 0, 0, 0) })
        }
        render()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(card); gap(this, 14); addView(counter); gap(this, 14); addView(row)
        }
    }

    /** Halaman Kalender: tanggal Hijriah hari ini, grid bulan Hijriah, peristiwa penting terdekat. */
    private fun buildKalenderPage(): LinearLayout {
        val d = resources.displayMetrics.density
        kalHijri = tv(26, ink).apply { typeface = tfMedium }
        kalMasehi = tv(12, sub).apply { setLineSpacing(2f, 1.3f) }
        val today = cardBox().apply {
            addView(tv(12, sub).apply { text = "HARI INI"; letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 10); addView(kalHijri); gap(this, 8); addView(kalMasehi)
        }
        fun arrow(text: String, onClick: () -> Unit) = tv(20, gold).apply {
            this.text = text; gravity = Gravity.CENTER; typeface = tfMedium
            background = box(Color.parseColor("#ECFDF5"), 22f)
            isClickable = true; minimumWidth = (44 * d).toInt(); minimumHeight = (44 * d).toInt()
            setOnClickListener { onClick() }
        }
        kalPrev = arrow("\u2039") { kalMonth--; if (kalMonth == 0) { kalMonth = 12; kalYear-- }; renderKalender() }
        kalNext = arrow("\u203A") { kalMonth++; if (kalMonth == 13) { kalMonth = 1; kalYear++ }; renderKalender() }
        val monthTv = tv(15, ink).apply { gravity = Gravity.CENTER; typeface = tfMedium }
        val monthRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(kalPrev); addView(monthTv, LinearLayout.LayoutParams(0, -2, 1f)); addView(kalNext)
        }
        kalGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val card = cardBox().apply {
            addView(monthRow); gap(this, 12); addView(kalGrid)
        }
        kalEvent = tv(13, sub).apply { setLineSpacing(5f, 1.35f) }
        val eventCard = cardBox().apply {
            addView(tv(12, sub).apply { text = "PERISTIWA BERIKUTNYA"; letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 10); addView(kalEvent)
        }
        updateKalToday()
        kalRender = {
            monthTv.text = "${Hijri.bulan[kalMonth - 1]} $kalYear H"
            kalEvent.text = peristiwaBerikutnya(Hijri.hariIni())
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(today); gap(this, 14); addView(card); gap(this, 14); addView(eventCard)
        }
    }
    private var kalRender: () -> Unit = {}

    /** Tanggal hari ini dalam Hijriah + Masehi untuk kartu atas halaman Kalender. */
    private fun updateKalToday() {
        val hijri = Hijri.hariIni()
        kalHijri.text = Hijri.labelLengkap(hijri)
        kalMasehi.text = SimpleDateFormat("d MMMM yyyy", Locale("id")).format(Date()) +
            "\n${hijri.hari} ${Hijri.bulan[hijri.bulan - 1]} ${hijri.tahun} H · hisab, bisa beda ±1 hari"
    }
    private fun peristiwaBerikutnya(today: Hijri.Tanggal): String {
        val all = (today.tahun..today.tahun + 1).flatMap { Hijri.peristiwa(it) }
        val next = all.map { it to Hijri.selisihHari(today, it.first) }.filter { it.second >= 0 }.minByOrNull { it.second }
            ?: return "—"
        val (tgl, nama) = next.first
        val greg = Hijri.keGregorian(tgl)
        // Tandai tanggal Masehi-nya: peristiwa Hijriah selalu jatuh di tanggal Masehi berbeda tiap tahun.
        val masehi = SimpleDateFormat("d MMMM yyyy", Locale("id")).format(
            java.util.GregorianCalendar(greg.tahun, greg.bulan - 1, greg.hari).time)
        return "$nama · ${tgl.hari} ${Hijri.bulan[tgl.bulan - 1]} ${tgl.tahun} H\n$masehi · ${if (next.second == 0) "hari ini" else "${next.second} hari lagi"}"
    }

    /** Gambar ulang grid bulan Hijriah yang sedang dipilih; hari ini ditandai pil hijau. */
    private fun renderKalender() {
        val d = resources.displayMetrics.density
        kalRender()
        val today = Hijri.hariIni()
        kalGrid.removeAllViews()
        val headers = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        headers.forEach { h ->
            head.addView(tv(11, navIdle).apply {
                text = h; gravity = Gravity.CENTER; typeface = tfMedium
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        kalGrid.addView(head); gap(kalGrid, 6)
        val len = Hijri.panjangBulan(kalYear, kalMonth)
        val firstDow = Hijri.hariPekan(Hijri.Tanggal(kalYear, kalMonth, 1)) - 1
        val cells = ArrayList<Int>(); repeat(firstDow) { cells.add(0) }
        for (day in 1..len) cells.add(day)
        while (cells.size % 7 != 0) cells.add(0)
        cells.chunked(7).forEach { week ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            week.forEach { day ->
                val isToday = day != 0 && today.tahun == kalYear && today.bulan == kalMonth && today.hari == day
                val cell = TextView(this).apply {
                    text = if (day == 0) "" else day.toString()
                    textSize = 13f; gravity = Gravity.CENTER
                    typeface = if (isToday) tfBold else tfRegular
                    setTextColor(if (isToday) Color.WHITE else if (day == 0) Color.TRANSPARENT else ink)
                    if (isToday) background = box(Color.parseColor("#047857"), 18f)
                }
                row.addView(cell, LinearLayout.LayoutParams(0, (34 * d).toInt(), 1f).apply {
                    setMargins((2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt())
                })
            }
            kalGrid.addView(row)
        }
    }

    /** Halaman Tasbih: penghitung besar yang bisa diketuk, target 33/99, getar tiap ketukan. */
    private fun buildTasbihPage(): LinearLayout {
        val d = resources.displayMetrics.density
        tasbihCount = tv(72, ink).apply { gravity = Gravity.CENTER; typeface = tfDisplay; text = "0"; includeFontPadding = false }
        tasbihTarget = tv(13, sub).apply { gravity = Gravity.CENTER; typeface = tfMedium }
        tasbihDots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun pill(text: String, selected: Boolean, onClick: () -> Unit) = TextView(this).apply {
            this.text = text; textSize = 13f; typeface = tfMedium; gravity = Gravity.CENTER
            setTextColor(if (selected) Color.WHITE else Color.parseColor("#047857"))
            background = box(if (selected) Color.parseColor("#047857") else Color.parseColor("#ECFDF5"), 22f)
            isClickable = true; minimumHeight = (42 * d).toInt()
            setOnClickListener { onClick() }
        }
        val target33 = pill("33", true) { tasbihTargetN = 33; tasbihN = 0; renderTasbih() }
        val target99 = pill("99", false) { tasbihTargetN = 99; tasbihN = 0; renderTasbih() }
        val reset = pill("Reset", false) { tasbihN = 0; renderTasbih() }
        val targets = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(target33, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, (5 * d).toInt(), 0) })
            addView(target99, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins((5 * d).toInt(), 0, 0, 0) })
        }
        val tap = tv(15, Color.WHITE).apply {
            text = "Ketuk untuk berdzikir"; gravity = Gravity.CENTER; typeface = tfMedium
            background = GradientDrawable().apply { cornerRadius = 28 * d; setColor(Color.parseColor("#047857")) }
            isClickable = true; minimumHeight = (64 * d).toInt()
            setOnClickListener {
                tasbihN = if (tasbihN >= tasbihTargetN) 1 else tasbihN + 1
                performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                renderTasbih()
            }
        }
        val card = cardBox().apply {
            addView(tv(12, sub).apply { text = "TASBIH"; letterSpacing = 0.28f; typeface = tfMedium; gravity = Gravity.CENTER })
            gap(this, 10); addView(tasbihCount); gap(this, 6); addView(tasbihTarget)
            gap(this, 14); addView(tasbihDots); gap(this, 16); addView(tap)
        }
        renderTasbih()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(card); gap(this, 14); addView(targets); gap(this, 10); addView(reset)
        }
    }

    private fun renderTasbih() {
        tasbihCount.text = tasbihN.toString()
        tasbihTarget.text = "Target $tasbihTargetN"
        val d = resources.displayMetrics.density
        tasbihDots.removeAllViews()
        val total = if (tasbihTargetN == 33) 33 else 11
        val filled = if (tasbihTargetN == 33) tasbihN % 34 else (tasbihN % 11)
        repeat(total) { i ->
            tasbihDots.addView(View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (i < filled) Color.parseColor("#047857") else Color.parseColor("#D1FAE5"))
                }
                layoutParams = LinearLayout.LayoutParams((7 * d).toInt(), (7 * d).toInt()).apply {
                    setMargins((2 * d).toInt(), 0, (2 * d).toInt(), 0)
                }
            })
        }
    }

    // Sensor + tick hanya hidup saat foreground; kalau tidak, baterai terkuras walau layar mati.
    override fun onResume() {
        super.onResume()
        resumed = true
        handler.post(tick)
        if (showKiblat) registerSensors()
    }

    override fun onPause() {
        resumed = false
        handler.removeCallbacks(tick)
        getSystemService(SensorManager::class.java).unregisterListener(this)
        super.onPause()
    }

    private fun dateText() =
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id")).format(Date()) + "\nKemenag RI"

    /** Isi kartu ayat dari hari ke-N; dipanggil saat start dan tiap ganti hari di tick. */
    private fun updateAyat() {
        val c = java.util.Calendar.getInstance()
        val key = "${c.get(java.util.Calendar.YEAR)}-${c.get(java.util.Calendar.DAY_OF_YEAR)}"
        if (key == ayatKey) return
        ayatKey = key
        val a = Ayat.hariIni()
        ayatArab.text = a.arab
        ayatArti.text = "\u201C${a.arti}\u201D"
        ayatSumber.text = a.sumber
    }

    private val tick = object : Runnable {
        override fun run() {
            dateTv.text = dateText() // header ikut ganti hari saat app terbuka melewati tengah malam
            updateAyat()
            updateKalToday()
            // Throttle 60s: fetch gagal (offline) tidak boleh di-retry tiap detik oleh tick.
            if (Prayer.isStale(this@MainActivity) && !fetching && System.currentTimeMillis() - lastFetchAt > 60_000) fetch()
            updateCountdown(); handler.postDelayed(this, 1000)
        }
    }

    private fun locate() {
        fun use(latLng: Pair<Double, Double>?) {
            if (latLng != null) { lat = latLng.first; lon = latLng.second }
            qibla = Prayer.qiblaBearing(lat, lon)
            qiblaInfo.text = "Kiblat %.1f° dari utara · %s\nLat %.4f, Lon %.4f".format(
                qibla, if (latLng != null) "lokasi GPS" else "Jakarta (fallback)", lat, lon)
        }
        val hasFine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) { // pilihan "Approximate" Android 12+ memberi COARSE saja; itu tetap lokasi yang usable
            if (Prayer.load(this).isNotEmpty()) { val p = Prayer.loc(this); lat = p.first; lon = p.second; use(p) } else use(null)
            fetch(); return
        }
        try {
            val lm = getSystemService(LocationManager::class.java)
            val provider = if (hasFine) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER // GPS wajib FINE
            if (Build.VERSION.SDK_INT >= 30) { // lokasi terkini, bukan last-known berumur jam-jaman
                fetch() // jangan tunggu GPS (bisa 30 dtk+): jadwal dari lokasi tersimpan dulu, callback memicu refetch
                lm.getCurrentLocation(provider, null, mainExecutor) { loc ->
                    use(loc?.let { it.latitude to it.longitude })
                    if (fetching) dirtyLoc = true else fetch()
                }
            }
            else {
                val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                use(loc?.let { it.latitude to it.longitude }); fetch()
            }
        } catch (_: SecurityException) { use(null); fetch() }
    }

    override fun onRequestPermissionsResult(req: Int, perms: Array<out String>, grants: IntArray) {
        super.onRequestPermissionsResult(req, perms, grants)
        if (req == 1) locate() // izin baru tiba setelah onCreate; tanpa ini run pertama selalu fallback
    }

    private fun fetch() {
        if (fetching || isFinishing) return // cegah spam tap = thread network ganda
        fetching = true; lastFetchAt = System.currentTimeMillis()
        val ctx = applicationContext
        Prayer.fetchFresh(ctx, lat, lon) { ok ->
            runOnUiThread {
                fetching = false
                if (isFinishing) return@runOnUiThread
                if (dirtyLoc) { dirtyLoc = false; fetch(); return@runOnUiThread }
                timesCache = Prayer.load(ctx)
                if (timesCache.isNotEmpty()) render(timesCache)
                val notifOff = Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                val exactOff = Build.VERSION.SDK_INT >= 31 &&
                    !getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()
                status.text = when {
                    !ok && timesCache.isEmpty() -> "Gagal memuat (perlu internet)."
                    notifOff -> "Jadwal tampil, tapi notifikasi azan belum diizinkan."
                    exactOff -> "Azan mungkin molor — ketuk untuk aktifkan izin alarm exact."
                    !ok -> "Offline — menampilkan jadwal terakhir."
                    else -> "Jadwal terpasang · azan akan dinotifikasikan"
                }
                // Sekali ditolak, flag askedExact membuat app tak pernah menanyakan lagi; status yang bisa diketuk adalah jalan pulangnya.
                status.setOnClickListener(if (exactOff) {
                    { startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) }
                } else null)
                status.isClickable = exactOff
            }
        }
    }

    private fun render(times: Map<String, String>) {
        val d = resources.displayMetrics.density
        val nowMs = System.currentTimeMillis()
        val avail = Prayer.names.filter { (times[it]?.let { t -> Prayer.at(t) } ?: -1L) >= 0 }
        if (avail.isEmpty()) return
        list.visibility = View.VISIBLE
        val next = avail.firstOrNull { Prayer.at(times[it]!!) > nowMs } ?: avail.first()
        val hasFuture = avail.any { Prayer.at(times[it]!!) > nowMs }
        list.removeAllViews()
        avail.forEach { name ->
            val time = times[name]!!
            val isNext = name == next
            val past = !isNext && hasFuture && Prayer.at(time) < nowMs
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding((18 * d).toInt(), (15 * d).toInt(), (18 * d).toInt(), (15 * d).toInt())
                if (isNext) background = box(Color.parseColor("#ECFDF5"), 14f).apply {
                    val lp = LinearLayout.LayoutParams(-1, -2); lp.setMargins((8 * d).toInt(), 0, (8 * d).toInt(), 0); layoutParams = lp
                }
            }
            val nameTv = tv(15, if (past) sub else ink, isNext).apply { text = Prayer.label(name); if (!isNext) typeface = tfRegular; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
            val timeTv = tv(15, if (isNext) gold else if (past) sub else ink, isNext).apply {
                text = Prayer.normalize(time); if (!isNext) typeface = tfMedium
                if (isNext) setTextColor(Color.parseColor("#047857"))
            }
            row.addView(nameTv)
            row.addView(timeTv)
            list.addView(row)
            if (name != avail.last()) list.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(-1, (1 * d).toInt()).apply { setMargins((18 * d).toInt(), 0, (18 * d).toInt(), 0) }
                setBackgroundColor(Color.parseColor("#F1F5F4"))
            })
        }
        updateCountdown()
    }

    private fun updateCountdown() {
        val times = timesCache; if (times.isEmpty()) return
        val nowMs = System.currentTimeMillis()
        val (name, atMs, tomorrow) = Prayer.nextPrayer(times, nowMs) ?: return
        heroName.text = "SHOLAT BERIKUTNYA · ${Prayer.label(name).uppercase()}"
        heroTime.text = Prayer.normalize(times[name] ?: "")
        val diff = atMs - nowMs
        heroCount.text = "dalam %d:%02d:%02d lagi%s".format(diff / 3600000, (diff / 60000) % 60, (diff / 1000) % 60, if (tomorrow) " (besok)" else "")
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) accel = e.values.clone()
        if (e.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) magnet = e.values.clone()
        val a = accel ?: return; val m = magnet ?: return
        if (!SensorManager.getRotationMatrix(rotMatrix, null, a, m)) return
        val raw = (Math.toDegrees(SensorManager.getOrientation(rotMatrix, orientValues)[0].toDouble()) + 360) % 360
        val prev = smoothAzimuth
        val rad = Math.toRadians(raw)
        val sm = if (prev == null) raw else {
            val p = Math.toRadians(prev)
            (Math.toDegrees(atan2(sin(p) * 0.75 + sin(rad) * 0.25, cos(p) * 0.75 + cos(rad) * 0.25)) + 360) % 360
        }
        smoothAzimuth = sm
        val delta = Prayer.angleDelta(qibla, sm) // positif = kiblat di kanan
        val ad = abs(delta).roundToInt()
        compass.azimuthDeg = sm.toFloat(); compass.qiblaDeg = qibla.toFloat()
        compass.aligned = ad < 4 && !compassBad; compass.invalidate()
        val hint = when {
            compassBad -> "Kompas tidak akurat — jauhkan HP dari magnet/logam"
            ad < 4 -> "Pas — kamu sudah menghadap kiblat"
            ad < 12 -> "Hampir pas · ${if (delta > 0) "kanan" else "kiri"} $ad° lagi"
            else -> "Putar ke ${if (delta > 0) "kanan" else "kiri"} $ad°"
        }
        if (hint != lastHint) { lastHint = hint; qiblaHint.text = hint } // sensor ~50Hz; teks hanya berubah bila derajat berubah
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {
        compassBad = a == SensorManager.SENSOR_STATUS_UNRELIABLE || a == SensorManager.SENSOR_STATUS_NO_CONTACT
    }
}

/** Ornamen bulan sabit emas kecil untuk hero. */
class CrescentView(ctx: android.content.Context) : View(ctx) {
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#6EE7B7") }
    private val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#065F46") }
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = height * 0.42f
        c.drawCircle(cx, cy, r, goldPaint)
        c.drawCircle(cx + r * 0.45f, cy - r * 0.25f, r * 0.82f, cutPaint)
        // Bintang empat sudut kecil di ujung bulan.
        val sx = cx + r * 0.95f; val sy = cy - r * 0.85f; val s = r * 0.20f
        val star = Path().apply {
            moveTo(sx, sy - s); quadTo(sx, sy, sx + s, sy); quadTo(sx, sy, sx, sy + s)
            quadTo(sx, sy, sx - s, sy); quadTo(sx, sy, sx, sy - s); close()
        }
        c.drawPath(star, goldPaint)
    }
}

/** Dial kompas: ring emas, tick 15°, label arah mata angin berputar mengikuti azimuth, penanda Ka'bah di bearing kiblat. */
class CompassView(ctx: android.content.Context) : View(ctx) {
    var azimuthDeg = 0f; var qiblaDeg = 295f; var aligned = false
    private val displayTf = ctx.resources.getFont(R.font.manrope_medium)
    private fun p(color: Int, stroke: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; if (stroke > 0f) { style = Paint.Style.STROKE; strokeWidth = stroke }
        textAlign = Paint.Align.CENTER
    }
    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f; val r = min(width, height) / 2f - 10 * d
        val gold = Color.parseColor("#047857"); val muted = Color.parseColor("#6B7280")
        c.drawCircle(cx, cy, r, p(Color.WHITE))
        c.drawCircle(cx, cy, r, p(if (aligned) gold else Color.parseColor("#D1D5DB"), 1.5f * d))
        val ringColor = if (aligned) gold else muted
        c.save(); c.rotate(-azimuthDeg, cx, cy)
        val tickPaint = p(Color.parseColor("#C3CAD2"), 1 * d)
        val labelPaint = p(Color.parseColor("#6B7280")).apply { textSize = 13 * d; typeface = displayTf }
        for (deg in 0 until 360 step 15) {
            val rad = Math.toRadians(deg.toDouble()); val long = deg % 90 == 0
            val r1 = r - (if (long) 16 * d else 10 * d)
            c.drawLine(cx + (sin(rad) * r1).toFloat(), cy - (cos(rad) * r1).toFloat(),
                cx + (sin(rad) * r).toFloat(), cy - (cos(rad) * r).toFloat(), tickPaint)
        }
        listOf("U" to 0, "T" to 90, "S" to 180, "B" to 270).forEach { (label, deg) ->
            val rad = Math.toRadians(deg.toDouble()); val rl = r - 26 * d
            c.drawText(label, cx + (sin(rad) * rl).toFloat(), cy - (cos(rad) * rl).toFloat() + 4 * d, labelPaint)
        }
        // Penanda Ka'bah pada bearing kiblat (di koordinat dial yang berputar).
        val q = Math.toRadians(qiblaDeg.toDouble()); val rq = r - 18 * d
        val qx = cx + (sin(q) * rq).toFloat(); val qy = cy - (cos(q) * rq).toFloat()
        c.save(); c.translate(qx, qy); c.rotate(qiblaDeg)
        val s = 11 * d
        c.drawRoundRect(-s, -s, s, s, 3 * d, 3 * d, p(Color.parseColor("#111827")))
        c.drawRect(-s, -s * 0.55f, s, -s * 0.1f, p(Color.parseColor("#FBBF24")))
        c.restore()
        c.restore()
        // Penanda atas tetap: segitiga emas = arah hadap HP sekarang.
        val tri = Path().apply {
            moveTo(cx, cy - r - 2 * d); lineTo(cx - 7 * d, cy - r - 14 * d); lineTo(cx + 7 * d, cy - r - 14 * d); close()
        }
        c.drawPath(tri, p(ringColor))
        c.drawCircle(cx, cy, 5 * d, p(ringColor))
    }
}
