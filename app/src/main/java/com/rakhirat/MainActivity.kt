package com.rakhirat

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

class MainActivity : Activity(), SensorEventListener {
    // Tema Emerald + Warm Gold: tenang, islami, kontras tinggi di mode terang maupun gelap.
    private val dark by lazy {
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
    private val ink by lazy { Color.parseColor(if (dark) "#F2F0E8" else "#14211B") }
    private val sub by lazy { Color.parseColor(if (dark) "#96A59D" else "#5E6B64") }
    private val gold by lazy { Color.parseColor(if (dark) "#DFC07D" else "#0A4A38") }
    private val primaryFill by lazy { Color.parseColor(if (dark) "#135C47" else "#0A4A38") }
    private val cardColor by lazy { Color.parseColor(if (dark) "#12201B" else "#FFFFFF") }
    private val borderColor by lazy { Color.parseColor(if (dark) "#22362D" else "#E6E2D6") }
    private val tintColor by lazy { Color.parseColor(if (dark) "#153328" else "#EAF2EE") }
    private val dotEmpty by lazy { Color.parseColor(if (dark) "#213B30" else "#D9E4DE") }
    private val bgTop by lazy { Color.parseColor(if (dark) "#0A1411" else "#F8F7F2") }
    private val bgBottom by lazy { Color.parseColor(if (dark) "#070E0B" else "#F1EFE6") }
    private val heroGold = Color.parseColor("#DFC07D"); private val heroInk = Color.parseColor("#F7F3E8")
    private val rippleLight = Color.parseColor("#2A0A4A38")
    private val rippleDark = Color.parseColor("#33DFC07D")
    private val rippleOnPrimary = Color.parseColor("#33FFFFFF")

    private lateinit var list: LinearLayout
    private lateinit var heroName: TextView; private lateinit var heroTime: TextView
    private lateinit var heroCount: TextView; private lateinit var status: TextView; private lateinit var heroBar: ThinBar
    private lateinit var compass: CompassView; private lateinit var qiblaInfo: TextView; private lateinit var qiblaHint: TextView
    private lateinit var jadwalPage: LinearLayout; private lateinit var kiblatPage: LinearLayout
    private lateinit var navJadwal: TextView; private lateinit var navKiblat: TextView
    private lateinit var navJadwalIcon: ImageView; private lateinit var navKiblatIcon: ImageView
    private val navIdle by lazy { Color.parseColor(if (dark) "#9CA3AF" else "#6B7280") } // >=4.5:1 di permukaan masing-masing mode
    private val tfDisplay by lazy { resources.getFont(R.font.manrope_light) } // angka hero & jam baris: ringan, lapang
    private lateinit var navJadwalItem: LinearLayout
    private lateinit var navKiblatItem: LinearLayout
    private fun navPillBg() = GradientDrawable().apply {
        cornerRadius = 18 * resources.displayMetrics.density; setColor(tintColor)
    }
    private lateinit var ayatArab: TextView; private lateinit var ayatArti: TextView; private lateinit var ayatSumber: TextView
    private var ayatKey = ""
    private lateinit var ayatPage: LinearLayout
    private lateinit var navAyat: TextView; private lateinit var navAyatIcon: ImageView; private lateinit var navAyatItem: LinearLayout
    private var ayatIdx = Ayat.indeksHariIni()
    private lateinit var kalPage: LinearLayout; private lateinit var tasbihPage: LinearLayout; private lateinit var settingsPage: LinearLayout
    private lateinit var setLocStatus: TextView; private lateinit var setNotifStatus: TextView
    private lateinit var setExactStatus: TextView; private lateinit var setInstallStatus: TextView
    private lateinit var navKal: TextView; private lateinit var navKalIcon: ImageView; private lateinit var navKalItem: LinearLayout
    private lateinit var navTasbih: TextView; private lateinit var navTasbihIcon: ImageView; private lateinit var navTasbihItem: LinearLayout
    private lateinit var kalHijri: TextView; private lateinit var kalMasehi: TextView; private lateinit var kalEvent: TextView
    private lateinit var kalGrid: LinearLayout; private lateinit var kalPrev: TextView; private lateinit var kalNext: TextView
    private var kalYear = Hijri.hariIni().tahun; private var kalMonth = Hijri.hariIni().bulan
    private lateinit var tasbihCount: TextView; private lateinit var tasbihTarget: TextView
    private lateinit var tasbihRing: TasbihRingView; private lateinit var tasbihDhikrArab: TextView
    private lateinit var tasbihP33: TextView; private lateinit var tasbihP99: TextView
    private val tasbihDhikrPills = ArrayList<TextView>()
    private var tasbihN = 0; private var tasbihTargetN = 33; private var tasbihDhikr = 0
    private var showKiblat = false; private var resumed = false
    private var currentPage = 0
    private lateinit var scrollView: ScrollView; private lateinit var navBar: LinearLayout
    private lateinit var dateTv: TextView
    private var lat = -6.2088; private var lon = 106.8456 // fallback Jakarta
    private var locFromGps = false // hanya koordinat dari GPS/last-known yang boleh disimpan permanen
    private var locSourceRes = 0 // label sumber lokasi untuk status di halaman Jadwal
    private var qibla = Prayer.qiblaBearing(lat, lon)
    private var declination = 0f
    private val handler = Handler(Looper.getMainLooper())
    private var accel: FloatArray? = null; private var magnet: FloatArray? = null
    private val rotMatrix = FloatArray(9); private val remapMatrix = FloatArray(9); private val orientValues = FloatArray(3) // dipakai ulang: event sensor ~50Hz
    private var smoothAzimuth: Double? = null
    private var timesCache: Map<String, String> = emptyMap()
    private var fetching = false
    private var lastFetchAt = 0L
    private var dirtyLoc = false // lokasi berubah di tengah fetch: ulangi sekali selesai
    private var compassBad = false
    private var compassAvailable = true
    private var lastHint = ""
    private var lastDayKey = ""
    private var lastFetchOk = true
    private var lastExactOk = true
    private var fetchAttempted = false

    private fun box(color: Int, radiusDp: Float): GradientDrawable {
        val d = resources.displayMetrics.density
        return GradientDrawable().apply { setColor(color); cornerRadius = radiusDp * d }
    }
    private fun ripple(content: GradientDrawable, radiusDp: Float, color: Int = if (dark) rippleDark else rippleLight) =
        RippleDrawable(ColorStateList.valueOf(color), content, box(Color.WHITE, radiusDp))
    // Font lokal (res/font): Manrope body. Bold = file Manrope-Bold asli, bukan faux-bold Roboto.
    private val tfRegular by lazy { resources.getFont(R.font.manrope_regular) }
    private val tfMedium by lazy { resources.getFont(R.font.manrope_medium) }
    private val tfBold by lazy { resources.getFont(R.font.manrope_bold) }

    /** Kartu putih bersih berbatas rambut tipis — tanpa bayangan tebal, tanpa efek kaca. */
    private fun cardBox(): LinearLayout {
        val d = resources.displayMetrics.density
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(cardColor, 28f).apply { setStroke((1 * d).toInt(), borderColor) }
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
            foreground = ripple(box(Color.TRANSPARENT, 18f), 18f)
            setOnClickListener { onClick() }
            addView(icon); addView(label)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Pulihkan state sebelum view dibangun supaya nilai awal widget sudah benar.
        val initPrefs = getSharedPreferences("rakhirat", 0)
        tasbihN = initPrefs.getInt("tasbihN", 0)
        tasbihTargetN = initPrefs.getInt("tasbihTargetN", 33).let { if (it == 99) 99 else 33 }
        tasbihDhikr = initPrefs.getInt("tasbihDhikr", 0).coerceIn(0, 2)
        savedInstanceState?.let {
            currentPage = it.getInt("page", 0)
            ayatIdx = it.getInt("ayatIdx", ayatIdx)
            tasbihN = it.getInt("tasbihN", tasbihN)
            tasbihTargetN = it.getInt("tasbihTargetN", tasbihTargetN)
            kalYear = it.getInt("kalYear", kalYear)
            kalMonth = it.getInt("kalMonth", kalMonth)
        }
        intent?.getIntExtra("openPage", -1)?.takeIf { it in 0..5 }?.let { currentPage = it }
        // Minta izin yang belum ada saja; jangan tanya ulang tiap cold start.
        val missing = ArrayList<String>()
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            missing.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 1)
        // Settings exact-alarm hanya sekali, bukan setiap cold start.
        if (Build.VERSION.SDK_INT >= 31 && !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
            && !getSharedPreferences("rakhirat", 0).getBoolean("askedExact", false)) {
            getSharedPreferences("rakhirat", 0).edit().putBoolean("askedExact", true).apply()
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        }

        val d = resources.displayMetrics.density; val pad = (20 * d).toInt()
        // Skala modular 12 / 16 / 18 / 24 / display: label mikro 12 letterspaced, isi 16, penekanan 18, wordmark 24, jam 72.
        heroName = tv(12, heroGold).apply { gravity = Gravity.CENTER; letterSpacing = 0.24f; typeface = tfMedium; text = getString(R.string.hero_loading) }
        heroTime = tv(68, heroInk).apply { gravity = Gravity.CENTER; typeface = tfDisplay; includeFontPadding = false; setLineSpacing(0f, 0.95f); text = getString(R.string.time_placeholder) }
        heroCount = tv(15, Color.parseColor("#E6E1D3")).apply { gravity = Gravity.CENTER; typeface = tfMedium }
        status = tv(12, Color.parseColor("#B9CFC4")).apply { gravity = Gravity.CENTER; text = getString(R.string.status_loading) }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        // Hero = satu-satunya blok gelap: gradien zamrud tenang + garis tepi emas rambut.
        val hero = cardBox().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0D5641"), Color.parseColor("#05291E"))).apply {
                cornerRadius = 28 * d
                setStroke((1 * d).toInt(), Color.parseColor("#45DFC07D"))
            }
            elevation = 4 * d
            setPadding((24 * d).toInt(), (24 * d).toInt(), (24 * d).toInt(), (22 * d).toInt())
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(CrescentView(this@MainActivity).apply {
                    layoutParams = LinearLayout.LayoutParams((20 * d).toInt(), (20 * d).toInt()); contentDescription = null
                })
                addView(View(this@MainActivity).apply { layoutParams = LinearLayout.LayoutParams((8 * d).toInt(), 1) })
                addView(heroName.apply { gravity = Gravity.START })
            })
            gap(this, 6); addView(heroTime.apply { gravity = Gravity.START })
            gap(this, 16)
            heroBar = ThinBar(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(-1, (4 * d).toInt())
            }
            addView(heroBar)
            gap(this, 12)
            addView(heroCount.apply { gravity = Gravity.START })
            gap(this, 4)
            addView(status.apply { gravity = Gravity.START })
        }

        list.background = box(cardColor, 28f).apply { setStroke((1 * d).toInt(), borderColor) }
        list.elevation = 1 * d
        list.setPadding(0, (6 * d).toInt(), 0, (6 * d).toInt())

        compass = CompassView(this).apply {
            contentDescription = getString(R.string.cd_compass)
            val s = (228 * d).toInt(); layoutParams = LinearLayout.LayoutParams(s, s).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
        qiblaHint = tv(17, ink).apply { gravity = Gravity.CENTER; typeface = tfMedium; text = getString(R.string.qibla_hint_default) }
        qiblaInfo = tv(12, sub).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.35f) }
        val qiblaCard = cardBox().apply {
            addView(tv(12, sub).apply { text = getString(R.string.qibla_label); gravity = Gravity.CENTER; letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 16); addView(compass); gap(this, 14); addView(qiblaHint); addView(qiblaInfo)
        }

        val refresh = Button(this).apply {
            text = getString(R.string.btn_refresh); textSize = 15f; typeface = tfMedium; setAllCaps(false)
            letterSpacing = 0.02f
            setTextColor(Color.parseColor("#F7F3E8"))
            background = ripple(box(primaryFill, 28f), 28f, rippleOnPrimary)
            stateListAnimator = null
            elevation = 0f
            minimumHeight = (52 * d).toInt(); contentDescription = getString(R.string.cd_refresh)
            setOnClickListener { if (!fetching) { status.text = getString(R.string.status_loading); locate(force = true) } }
        }

        // Ayat hari ini: kartu tenang di bawah daftar jadwal.
        ayatArab = tv(21, ink).apply { gravity = Gravity.END; setLineSpacing(12f, 1.45f); textDirection = View.TEXT_DIRECTION_RTL }
        ayatArti = tv(13, sub).apply { setLineSpacing(4f, 1.35f) }
        ayatSumber = tv(12, gold).apply { typeface = tfMedium }
        val ayatCard = cardBox().apply {
            addView(tv(12, sub).apply { text = getString(R.string.ayat_today_label); letterSpacing = 0.24f; typeface = tfMedium })
            gap(this, 12); addView(ayatArab); gap(this, 12); addView(ayatArti); gap(this, 8); addView(ayatSumber)
        }
        updateAyat()

        // Urutan utama: Hero sholat berikutnya -> Daftar 6 waktu -> Ayat hari ini -> Perbarui lokasi.
        jadwalPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(hero); gap(this, 16); addView(list); gap(this, 16); addView(ayatCard); gap(this, 18); addView(refresh)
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
        settingsPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            addView(buildSettingsPage())
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(ImageView(this@MainActivity).apply {
                    setImageResource(R.drawable.logo_mark); contentDescription = getString(R.string.cd_logo)
                    layoutParams = LinearLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt())
                })
                addView(View(this@MainActivity).apply { layoutParams = LinearLayout.LayoutParams((10 * d).toInt(), 1) })
                addView(tv(22, ink, true).apply { text = getString(R.string.app_name); letterSpacing = -0.02f })
                dateTv = tv(11, sub).apply {
                    text = dateText(); letterSpacing = 0.02f; gravity = Gravity.END; setLineSpacing(2f, 1f)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                }
                addView(dateTv)
                // Gear Pengaturan di header (bukan tab ke-6: nav bawah tetap 5). Area sentuh 48dp.
                addView(LinearLayout(this@MainActivity).apply {
                    gravity = Gravity.CENTER
                    minimumWidth = (48 * d).toInt(); minimumHeight = (48 * d).toInt()
                    isClickable = true; contentDescription = getString(R.string.cd_settings)
                    setOnClickListener { showPage(5) }
                    addView(ImageView(this@MainActivity).apply {
                        setImageResource(R.drawable.ic_gear)
                        setColorFilter(sub); contentDescription = null
                        layoutParams = LinearLayout.LayoutParams((22 * d).toInt(), (22 * d).toInt())
                    })
                })
            })
            gap(this, 18)
            addView(FrameLayout(this@MainActivity).apply { addView(jadwalPage); addView(kiblatPage); addView(ayatPage); addView(kalPage); addView(tasbihPage); addView(settingsPage) })
            gap(this, 20)
        }
        // Menu bawah: ikon + label, Jadwal | Kiblat | Ayat | Kalender | Tasbih, satu pil lembut menandai tab aktif.
        navJadwalIcon = navIcon(R.drawable.ic_jadwal, ink)
        navKiblatIcon = navIcon(R.drawable.ic_kiblat, navIdle)
        navAyatIcon = navIcon(R.drawable.ic_ayat, navIdle)
        navKalIcon = navIcon(R.drawable.ic_kalender, navIdle)
        navTasbihIcon = navIcon(R.drawable.ic_tasbih, navIdle)
        navJadwal = tv(10, ink).apply {
            text = getString(R.string.nav_jadwal); gravity = Gravity.CENTER; typeface = tfBold; isClickable = false; letterSpacing = 0.03f
        }
        navKiblat = tv(10, navIdle).apply {
            text = getString(R.string.nav_kiblat); gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navAyat = tv(10, navIdle).apply {
            text = getString(R.string.nav_ayat); gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navKal = tv(10, navIdle).apply {
            text = getString(R.string.nav_kalender); gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navTasbih = tv(10, navIdle).apply {
            text = getString(R.string.nav_tasbih); gravity = Gravity.CENTER; typeface = tfMedium; isClickable = false; letterSpacing = 0.03f
        }
        navJadwalItem = navItem(navJadwalIcon, navJadwal) { showPage(0) }
        navKiblatItem = navItem(navKiblatIcon, navKiblat) { showPage(1) }
        navAyatItem = navItem(navAyatIcon, navAyat) { showPage(2) }
        navKalItem = navItem(navKalIcon, navKal) { showPage(3) }
        navTasbihItem = navItem(navTasbihIcon, navTasbih) { showPage(4) }
        // Nav bar melayang ala Material You: kartu terpisah dengan radius penuh dari tepi + bayangan lembut,
        // menggantikan bar datar nempel tepi layar.
        navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = box(cardColor, 28f)
            elevation = 8 * d
            layoutParams = LinearLayout.LayoutParams(-1, (68 * d).toInt()).apply {
                setMargins((16 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), (12 * d).toInt())
            }
            listOf(navJadwalItem, navKiblatItem, navAyatItem, navKalItem, navTasbihItem).forEachIndexed { i, item ->
                val ml = if (i == 0) 8 else 1; val mr = if (i == 4) 8 else 1
                addView(item, LinearLayout.LayoutParams(0, -1, 1f).apply {
                    setMargins((ml * d).toInt(), (8 * d).toInt(), (mr * d).toInt(), (8 * d).toInt())
                })
            }
        }
        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f); addView(root)
            isFillViewport = true
        }

        // Latar: gradien putih -> hijau sangat tipis, tanpa orb/silau — bersih ala Swiss minimal.
        setContentView(FrameLayout(this).apply {
            addView(View(this@MainActivity).apply {
                layoutParams = FrameLayout.LayoutParams(-1, -1)
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(bgTop, bgBottom))
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(-1, -1)
                addView(scrollView)
                addView(navBar)
            })
        })
        // targetSdk 36 = edge-to-edge di API 35+: ruang status bar & gesture bar diambil dari insets asli, bukan angka tetap.
        // Di API < 35 jendela belum edge-to-edge, sistem sudah menggeser konten sendiri — jangan ditambah lagi.
        val content = findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0)
        content.setOnApplyWindowInsetsListener { _, insets ->
            if (Build.VERSION.SDK_INT >= 35) {
                val b = insets.getInsets(WindowInsets.Type.systemBars())
                scrollView.setPadding(0, b.top, 0, 0)
                // Nav melayang: jarak bawahnya tumbuh sebesar gesture/nav bar, isinya tidak pernah tertutup sistem.
                val lp = navBar.layoutParams as android.view.ViewGroup.MarginLayoutParams
                val want = (12 * d).toInt() + b.bottom
                if (lp.bottomMargin != want) { lp.bottomMargin = want; navBar.layoutParams = lp }
            }
            insets
        }
        content.requestApplyInsets()
        // Ikon status bar: theme selalu memasang LIGHT_STATUS_BAR; di mode gelap ia harus padam agar ikon terang terlihat.
        if (dark) window.decorView.systemUiVisibility =
            window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()

        // Halaman awal = halaman tersimpan (default Jadwal): pil + warna tab aktif harus sama sejak cold start.
        showPage(currentPage)
        lastDayKey = dayKey()
        timesCache = Prayer.load(this); if (timesCache.isNotEmpty()) render(timesCache)
        locate()
        lastExactOk = Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        checkForUpdate()
    }

    /** Cek rilis GitHub sekali sehari (atau paksa dari Pengaturan); dialog hanya bila ada versi lebih baru yang belum dilewati user. */
    private fun checkForUpdate(force: Boolean = false) {
        Updater.maybeCheck(applicationContext, force) { version, apk ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                android.app.AlertDialog.Builder(this).apply {
                    setTitle(getString(R.string.update_title, version))
                    setMessage(getString(R.string.update_msg))
                    setPositiveButton(R.string.update_download) { _, _ ->
                        // Tap notif DownloadManager membuka installer; di sini cukup izin install yang dicek/diminta.
                        if (!packageManager.canRequestPackageInstalls()) {
                            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                android.net.Uri.parse("package:$packageName")))
                        } else Updater.download(applicationContext, apk, version)
                    }
                    setNegativeButton(R.string.update_later) { _, _ -> Updater.skip(applicationContext, version) }
                    setOnCancelListener { Updater.skip(applicationContext, version) }
                }.show()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", currentPage)
        outState.putInt("ayatIdx", ayatIdx)
        outState.putInt("tasbihN", tasbihN)
        outState.putInt("tasbihTargetN", tasbihTargetN)
        outState.putInt("kalYear", kalYear)
        outState.putInt("kalMonth", kalMonth)
    }

    private fun registerSensors() {
        val sm = getSystemService(SensorManager::class.java)
        val a = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val m = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (a == null || m == null) {
            compassAvailable = false
            qiblaHint.text = getString(R.string.hint_no_sensor)
            return
        }
        compassAvailable = true
        if (qiblaHint.text == getString(R.string.hint_no_sensor)) qiblaHint.text = getString(R.string.qibla_hint_default)
        sm.registerListener(this, a, SensorManager.SENSOR_DELAY_UI)
        sm.registerListener(this, m, SensorManager.SENSOR_DELAY_UI)
    }

    /** Pindah halaman 0=Jadwal, 1=Kiblat, 2=Ayat, 3=Kalender, 4=Tasbih, 5=Pengaturan (dari gear header); sensor kompas hanya menyala di halaman Kiblat. */
    private fun showPage(page: Int) {
        currentPage = page
        showKiblat = page == 1
        jadwalPage.visibility = if (page == 0) View.VISIBLE else View.GONE
        kiblatPage.visibility = if (page == 1) View.VISIBLE else View.GONE
        ayatPage.visibility = if (page == 2) View.VISIBLE else View.GONE
        kalPage.visibility = if (page == 3) View.VISIBLE else View.GONE
        tasbihPage.visibility = if (page == 4) View.VISIBLE else View.GONE
        settingsPage.visibility = if (page == 5) View.VISIBLE else View.GONE
        scrollView.scrollTo(0, 0) // tiap tab mulai dari atas, bukan posisi scroll tab sebelumnya
        if (page == 3) renderKalender()
        if (page == 5) renderSettings() // status izin selalu segar tiap halaman dibuka
        val active = gold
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

    /** Halaman Pengaturan (gear di header): status izin + toggle yang benar-benar mengubah perilaku app. */
    private fun buildSettingsPage(): LinearLayout {
        val d = resources.displayMetrics.density
        val prefs = getSharedPreferences("rakhirat", 0)
        fun section(label: String) = tv(12, sub).apply { text = label; letterSpacing = 0.28f; typeface = tfMedium }
        fun rowTitle(t: String) = tv(15, ink).apply { text = t; typeface = tfMedium }
        fun rowDesc() = tv(12, sub).apply { setLineSpacing(2f, 1.3f) }
        fun pill(text: String, onClick: () -> Unit) = TextView(this).apply {
            this.text = text; textSize = 13f; typeface = tfMedium; setAllCaps(false)
            gravity = Gravity.CENTER; setTextColor(gold); background = ripple(box(tintColor, 22f), 22f)
            isClickable = true; minimumHeight = (42 * d).toInt(); minimumWidth = (110 * d).toInt()
            setPadding((14 * d).toInt(), 0, (14 * d).toInt(), 0)
            setOnClickListener { onClick() }
        }
        fun texts(title: TextView, desc: TextView) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL // layoutParams dipasang pemanggil sesuai orientasi parent (fix kartu raksasa)
            addView(title); addView(desc)
        }
        fun switchRow(titleText: String, descText: String, checked: Boolean, onChange: (Boolean) -> Unit) =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                addView(texts(rowTitle(titleText), rowDesc().apply { text = descText }), LinearLayout.LayoutParams(0, -2, 1f))
                addView(Switch(this@MainActivity).apply {
                    isChecked = checked
                    setOnCheckedChangeListener { _, b -> onChange(b) }
                })
            }
        fun appSettings() = startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.parse("package:$packageName")))

        // Lokasi: level izin + sumber koordinat sekarang, refresh GPS, jalan pintas ke setting app.
        setLocStatus = rowDesc()
        val locCard = cardBox().apply {
            addView(section(getString(R.string.set_location))); gap(this, 12)
            addView(texts(rowTitle(getString(R.string.set_loc_row)), setLocStatus), LinearLayout.LayoutParams(-1, -2)); gap(this, 14)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                addView(pill(getString(R.string.btn_refresh)) { locate(force = true) },
                    LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, (5 * d).toInt(), 0) })
                addView(pill(getString(R.string.set_open)) { appSettings() },
                    LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins((5 * d).toInt(), 0, 0, 0) })
            })
        }
        // Pengingat: izin notif, alarm exact, toggle ayat harian.
        setNotifStatus = rowDesc(); setExactStatus = rowDesc()
        val remindCard = cardBox().apply {
            addView(section(getString(R.string.set_reminders))); gap(this, 12)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                addView(texts(rowTitle(getString(R.string.set_notif_title)), setNotifStatus), LinearLayout.LayoutParams(0, -2, 1f))
                addView(pill(getString(R.string.set_open)) {
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                })
            })
            gap(this, 16)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                addView(texts(rowTitle(getString(R.string.set_exact_title)), setExactStatus), LinearLayout.LayoutParams(0, -2, 1f))
                addView(pill(getString(R.string.set_open)) {
                    if (Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                })
            })
            gap(this, 16)
            addView(switchRow(getString(R.string.set_ayat_title), getString(R.string.set_ayat_desc),
                prefs.getBoolean("ayatNotif", true)) { on ->
                prefs.edit().putBoolean("ayatNotif", on).apply()
                if (on) Prayer.scheduleAyat(applicationContext, false) else Prayer.cancelAyat(applicationContext)
            })
        }
        // Pembaruan: toggle cek otomatis, cek sekarang, izin install.
        setInstallStatus = rowDesc()
        val updateCard = cardBox().apply {
            addView(section(getString(R.string.set_update))); gap(this, 12)
            addView(switchRow(getString(R.string.set_autoupdate_title), getString(R.string.set_autoupdate_desc),
                prefs.getBoolean("autoUpdate", true)) { on ->
                prefs.edit().putBoolean("autoUpdate", on).apply()
            })
            gap(this, 16)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2)
                addView(texts(rowTitle(getString(R.string.set_install_title)), setInstallStatus), LinearLayout.LayoutParams(0, -2, 1f))
                addView(pill(getString(R.string.set_open)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        android.net.Uri.parse("package:$packageName")))
                })
            })
            gap(this, 14)
            addView(pill(getString(R.string.set_check_now)) {
                Toast.makeText(this@MainActivity, getString(R.string.update_checking), Toast.LENGTH_SHORT).show()
                checkForUpdate(force = true)
            }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2) })
        }
        // Tentang: versi terpasang + tautan rilis.
        val aboutCard = cardBox().apply {
            addView(section(getString(R.string.set_about))); gap(this, 12)
            val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "" }
            addView(rowTitle(getString(R.string.set_version, ver ?: "")).apply { gravity = Gravity.CENTER }); gap(this, 14)
            addView(pill(getString(R.string.set_github)) {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/rerektz/rakhirat/releases/latest")))
            }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2) })
        }
        renderSettings()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(tv(20, ink, true).apply { text = getString(R.string.set_title) })
            gap(this, 16); addView(locCard); gap(this, 14); addView(remindCard); gap(this, 14); addView(updateCard); gap(this, 14); addView(aboutCard)
        }
    }

    /** Segarkan teks status izin di halaman Pengaturan; dipanggil tiap halaman dibuka dan tiap resume. */
    private fun renderSettings() {
        if (!::setLocStatus.isInitialized) return
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        setLocStatus.text = getString(when { fine -> R.string.set_loc_precise; coarse -> R.string.set_loc_approx; else -> R.string.set_loc_none }) +
            if (locSourceRes != 0) " · " + getString(locSourceRes) else ""
        fun setStatus(tv: TextView, off: Boolean) {
            tv.text = getString(if (off) R.string.set_inactive else R.string.set_active)
            tv.setTextColor(if (off) gold else sub)
        }
        setStatus(setNotifStatus, Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
        setStatus(setExactStatus, Build.VERSION.SDK_INT >= 31 &&
            !getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
        setStatus(setInstallStatus, !packageManager.canRequestPackageInstalls())
    }

    /** Isi halaman Ayat: satu ayat besar + tombol Sebelumnya/Berikutnya + penghitung. */
    private fun buildAyatPage(): LinearLayout {
        val d = resources.displayMetrics.density
        val arab = tv(24, ink).apply { gravity = Gravity.END; setLineSpacing(12f, 1.45f); textDirection = View.TEXT_DIRECTION_RTL }
        val arti = tv(14, sub).apply { setLineSpacing(6f, 1.35f) }
        val sumber = tv(13, gold).apply { typeface = tfMedium }
        val counter = tv(11, navIdle).apply { gravity = Gravity.CENTER; letterSpacing = 0.08f; typeface = tfMedium }
        val card = cardBox().apply {
            addView(tv(12, sub).apply { text = getString(R.string.ayat_pilihan_label); letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 14); addView(arab); gap(this, 14); addView(arti); gap(this, 10); addView(sumber)
        }
        fun render() {
            val a = Ayat.daftar[ayatIdx]
            arab.text = a.arab; arti.text = getString(R.string.ayat_quote, a.arti); sumber.text = a.sumber
            counter.text = getString(R.string.ayat_counter, ayatIdx + 1, Ayat.daftar.size)
        }
        fun pill(text: String, onClick: () -> Unit) = TextView(this).apply {
            this.text = text; textSize = 13f; typeface = tfMedium; setAllCaps(false)
            gravity = Gravity.CENTER; setTextColor(gold)
            background = ripple(box(tintColor, 24f), 24f)
            isClickable = true; minimumHeight = (46 * d).toInt()
            setOnClickListener { onClick() }
        }
        val prev = pill(getString(R.string.btn_prev)) { ayatIdx = (ayatIdx - 1 + Ayat.daftar.size) % Ayat.daftar.size; render() }
        val next = pill(getString(R.string.btn_next)) { ayatIdx = (ayatIdx + 1) % Ayat.daftar.size; render() }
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
            addView(tv(12, sub).apply { text = getString(R.string.hari_ini); letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 10); addView(kalHijri); gap(this, 8); addView(kalMasehi)
        }
        fun arrow(text: String, onClick: () -> Unit) = tv(20, gold).apply {
            this.text = text; gravity = Gravity.CENTER; typeface = tfMedium
            background = ripple(box(tintColor, 22f), 22f)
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
            addView(tv(12, sub).apply { text = getString(R.string.peristiwa_berikutnya); letterSpacing = 0.28f; typeface = tfMedium })
            gap(this, 10); addView(kalEvent)
        }
        updateKalToday()
        kalRender = {
            monthTv.text = getString(R.string.hijri_month_title, Hijri.bulan[kalMonth - 1], kalYear)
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
        kalMasehi.text = getString(R.string.kal_today_sub,
            SimpleDateFormat("d MMMM yyyy", Locale("id")).format(Date()))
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
        val whenText = if (next.second == 0) getString(R.string.countdown_today) else getString(R.string.countdown_days, next.second)
        return getString(R.string.event_format, nama, tgl.hari, Hijri.bulan[tgl.bulan - 1], tgl.tahun, masehi, whenText)
    }

    /** Gambar ulang grid bulan Hijriah yang sedang dipilih; hari ini ditandai pil hijau. */
    private fun renderKalender() {
        val d = resources.displayMetrics.density
        kalRender()
        val today = Hijri.hariIni()
        kalGrid.removeAllViews()
        val headers = resources.getStringArray(R.array.weekdays_short)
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
                    if (isToday) background = box(primaryFill, 18f)
                }
                row.addView(cell, LinearLayout.LayoutParams(0, (34 * d).toInt(), 1f).apply {
                    setMargins((2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt())
                })
            }
            kalGrid.addView(row)
        }
    }

    private fun saveTasbih() {
        getSharedPreferences("rakhirat", 0).edit()
            .putInt("tasbihN", tasbihN)
            .putInt("tasbihTargetN", tasbihTargetN)
            .putInt("tasbihDhikr", tasbihDhikr)
            .apply()
    }

    /** Halaman Tasbih: ring progres melingkar, pilihan bacaan dzikir, simpan otomatis. */
    private fun buildTasbihPage(): LinearLayout {
        val d = resources.displayMetrics.density
        val arabRes = listOf(R.string.dhikr_subhanallah, R.string.dhikr_alhamdulillah, R.string.dhikr_allahuakbar)
        val latinRes = listOf(R.string.dhikr_latin_1, R.string.dhikr_latin_2, R.string.dhikr_latin_3)
        tasbihDhikrArab = tv(26, ink).apply { gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL }
        tasbihCount = tv(58, ink).apply { gravity = Gravity.CENTER; typeface = tfDisplay; includeFontPadding = false }
        tasbihTarget = tv(12, sub).apply { gravity = Gravity.CENTER; typeface = tfMedium; letterSpacing = 0.08f }
        tasbihRing = TasbihRingView(this, if (dark) Color.parseColor("#DFC07D") else Color.parseColor("#0A4A38"), dotEmpty)
        fun pill(text: String, onClick: () -> Unit) = TextView(this).apply {
            this.text = text; textSize = 12f; typeface = tfMedium; gravity = Gravity.CENTER
            isClickable = true; minimumHeight = (40 * d).toInt()
            setOnClickListener { onClick() }
        }
        tasbihDhikrPills.clear()
        val dhikrRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            latinRes.forEachIndexed { idx, resId ->
                val p = pill(getString(resId)) {
                    tasbihDhikr = idx; tasbihN = 0; saveTasbih(); renderTasbih()
                }
                tasbihDhikrPills.add(p)
                addView(p, LinearLayout.LayoutParams(0, -2, 1f).apply {
                    setMargins(if (idx == 0) 0 else (4 * d).toInt(), 0, if (idx == 2) 0 else (4 * d).toInt(), 0)
                })
            }
        }
        tasbihP33 = pill(getString(R.string.tasbih_33)) { tasbihTargetN = 33; tasbihN = 0; saveTasbih(); renderTasbih() }
        tasbihP99 = pill(getString(R.string.tasbih_99)) { tasbihTargetN = 99; tasbihN = 0; saveTasbih(); renderTasbih() }
        val reset = pill(getString(R.string.tasbih_reset)) { tasbihN = 0; saveTasbih(); renderTasbih() }.apply {
            setTextColor(sub)
            background = ripple(box(cardColor, 22f).apply { setStroke((1 * d).toInt(), borderColor) }, 22f)
        }
        val targets = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(tasbihP33, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, (5 * d).toInt(), 0) })
            addView(tasbihP99, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins((5 * d).toInt(), 0, 0, 0) })
        }
        val ringBox = FrameLayout(this).apply {
            val s = (210 * d).toInt()
            layoutParams = LinearLayout.LayoutParams(s, s).apply { gravity = Gravity.CENTER_HORIZONTAL }
            isClickable = true
            foreground = ripple(box(Color.TRANSPARENT, 105f), 105f)
            setOnClickListener {
                tasbihN = if (tasbihN >= tasbihTargetN) 0 else tasbihN + 1
                val done = tasbihN == tasbihTargetN
                performHapticFeedback(
                    if (done) android.view.HapticFeedbackConstants.LONG_PRESS
                    else android.view.HapticFeedbackConstants.KEYBOARD_TAP
                )
                if (done) tasbihDhikr = (tasbihDhikr + 1) % arabRes.size
                saveTasbih()
                renderTasbih()
            }
            addView(tasbihRing, FrameLayout.LayoutParams(-1, -1))
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                addView(tasbihCount); gap(this, 2); addView(tasbihTarget)
            }, FrameLayout.LayoutParams(-1, -1))
        }
        val tapHint = tv(13, sub).apply { text = getString(R.string.tasbih_tap); gravity = Gravity.CENTER; typeface = tfMedium }
        val card = cardBox().apply {
            addView(tv(12, sub).apply { text = getString(R.string.tasbih_label); letterSpacing = 0.24f; typeface = tfMedium; gravity = Gravity.CENTER })
            gap(this, 10); addView(tasbihDhikrArab)
            gap(this, 16); addView(ringBox); gap(this, 14); addView(tapHint)
        }
        renderTasbih()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(dhikrRow); gap(this, 12); addView(card); gap(this, 14); addView(targets); gap(this, 10); addView(reset)
        }
    }

    private fun renderTasbih() {
        val arabRes = listOf(R.string.dhikr_subhanallah, R.string.dhikr_alhamdulillah, R.string.dhikr_allahuakbar)
        tasbihDhikrArab.text = getString(arabRes[tasbihDhikr.coerceIn(0, 2)])
        tasbihCount.text = String.format(Locale.US, "%d", tasbihN)
        tasbihTarget.text = getString(R.string.tasbih_target, tasbihTargetN)
        tasbihRing.fraction = tasbihN.toFloat() / tasbihTargetN.coerceAtLeast(1)
        val activeText = Color.parseColor("#F7F3E8")
        tasbihDhikrPills.forEachIndexed { idx, p ->
            val on = idx == tasbihDhikr
            p.setTextColor(if (on) activeText else gold)
            p.background = ripple(box(if (on) primaryFill else tintColor, 20f), 20f, if (on) rippleOnPrimary else if (dark) rippleDark else rippleLight)
        }
        listOf(tasbihP33 to 33, tasbihP99 to 99).forEach { (pill, n) ->
            val on = tasbihTargetN == n
            pill.setTextColor(if (on) activeText else gold)
            pill.background = ripple(box(if (on) primaryFill else tintColor, 22f), 22f, if (on) rippleOnPrimary else if (dark) rippleDark else rippleLight)
        }
    }

    // Sensor + tick hanya hidup saat foreground; kalau tidak, baterai terkuras walau layar mati.
    override fun onResume() {
        super.onResume()
        resumed = true
        handler.post(tick)
        if (showKiblat) registerSensors()
        // Izin exact alarm bisa diberikan saat user kembali dari Settings: pasang ulang alarm tanpa nunggu fetch.
        if (Build.VERSION.SDK_INT >= 31) {
            val exactOk = getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
            if (exactOk && !lastExactOk) Prayer.scheduleAll(applicationContext)
            lastExactOk = exactOk
        }
        // Status hanya di-refresh kalau sudah pernah ada fetch/jadwal; saat cold start biarkan teks "Memuat jadwal…".
        if (fetchAttempted || timesCache.isNotEmpty()) updateStatus(lastFetchOk)
        if (currentPage == 5) renderSettings() // kembali dari setting sistem: status izin bisa berubah
    }

    override fun onPause() {
        resumed = false
        handler.removeCallbacks(tick)
        getSystemService(SensorManager::class.java).unregisterListener(this)
        super.onPause()
    }

    private fun dateText() =
        getString(R.string.date_header, SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id")).format(Date()), Hijri.label(Hijri.hariIni()))

    private fun dayKey(): String {
        val c = java.util.Calendar.getInstance()
        return "${c.get(java.util.Calendar.YEAR)}-${c.get(java.util.Calendar.DAY_OF_YEAR)}"
    }

    /** Isi kartu ayat dari hari ke-N; dipanggil saat start dan tiap ganti hari di tick. */
    private fun updateAyat() {
        val key = dayKey()
        if (key == ayatKey) return
        ayatKey = key
        val a = Ayat.hariIni()
        ayatArab.text = a.arab
        ayatArti.text = getString(R.string.ayat_quote, a.arti)
        ayatSumber.text = a.sumber
    }

    private val tick = object : Runnable {
        override fun run() {
            // Header & kalender hanya berubah saat ganti hari: jangan format tanggal tiap detik.
            val key = dayKey()
            if (key != lastDayKey) {
                lastDayKey = key
                dateTv.text = dateText()
                updateAyat()
                updateKalToday()
                if (currentPage == 3) renderKalender()
            }
            // Throttle 60s: fetch gagal (offline) tidak boleh di-retry tiap detik oleh tick.
            if (Prayer.isStale(this@MainActivity) && !fetching && System.currentTimeMillis() - lastFetchAt > 60_000) fetch()
            updateCountdown(); handler.postDelayed(this, 1000)
        }
    }

    private fun applyLocation(latLng: Pair<Double, Double>?, sourceRes: Int) {
        locSourceRes = sourceRes
        locFromGps = latLng != null && sourceRes == R.string.source_gps
        if (latLng != null) { lat = latLng.first; lon = latLng.second }
        qibla = Prayer.qiblaBearing(lat, lon)
        declination = GeomagneticField(lat.toFloat(), lon.toFloat(), 0f, System.currentTimeMillis()).declination
        qiblaInfo.text = getString(R.string.qibla_info, String.format(Locale.US, "%.1f", qibla), getString(sourceRes),
            String.format(Locale.US, "%.4f", lat), String.format(Locale.US, "%.4f", lon))
        compass.qiblaDeg = qibla.toFloat()
        if (currentPage == 5) renderSettings() // sumber lokasi di halaman Pengaturan ikut berubah setelah GPS fix
        // Status jadwal ikut menyebut sumber lokasi supaya fallback Jakarta terlihat, bukan diam-diam.
        if (fetchAttempted) updateStatus(lastFetchOk)
    }

    /** Lokasi terakhir yang diketahui sistem dari provider mana pun; null bila belum ada sama sekali. */
    private fun lastKnown(lm: LocationManager): Pair<Double, Double>? {
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            try {
                lm.getLastKnownLocation(p)?.let { return it.latitude to it.longitude }
            } catch (_: SecurityException) { /* provider butuh izin lebih tinggi: coba berikutnya */ }
        }
        return null
    }

    /** force=true dari tombol Perbarui; selain itu fetch hanya bila jadwal basi/kosong. */
    private fun locate(force: Boolean = false) {
        val prefs = getSharedPreferences("rakhirat", 0)
        val hasSaved = prefs.contains("lat")
        val saved = Prayer.loc(this)
        applyLocation(if (hasSaved) saved else null, if (hasSaved) R.string.source_saved else R.string.source_fallback)
        val needFetch = { force || Prayer.isStale(this) || timesCache.isEmpty() }
        val hasFine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) { // pilihan "Approximate" Android 12+ memberi COARSE saja; itu tetap lokasi yang usable
            if (needFetch()) fetch()
            return
        }
        try {
            val lm = getSystemService(LocationManager::class.java)
            val provider = if (hasFine) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER // GPS wajib FINE
            if (Build.VERSION.SDK_INT >= 30) {
                // 1) Last-known dari provider mana pun dipakai seketika: biasanya sudah terisi hitungan detik
                //    oleh sistem/app lain, jadi jadwal langsung daerah user tanpa menunggu GPS.
                val lk = lastKnown(lm)
                if (lk != null) applyLocation(lk, R.string.source_gps)
                if (needFetch() || (lk != null && saved != lk)) fetch() // fetch() no-op bila sedang berlangsung; callback di bawah memicu refetch
                // 2) Lokasi terkini berantai: provider utama (GPS bila FINE) → provider lain (Network cepat di dalam ruangan).
                fun onFix(p: Pair<Double, Double>?) {
                    if (p != null) {
                        applyLocation(p, R.string.source_gps)
                        if (fetching) dirtyLoc = true else if (needFetch() || saved != p) fetch()
                    } else if (needFetch()) fetch()
                }
                fun tryCurrent(prov: String, other: String, depth: Int) {
                    try {
                        lm.getCurrentLocation(prov, null, mainExecutor) { loc ->
                            if (loc != null) onFix(loc.latitude to loc.longitude)
                            else if (depth == 0) tryCurrent(other, prov, 1) // sekali saja pindah provider, lalu menyerah
                            else onFix(null)
                        }
                    } catch (_: SecurityException) {
                        if (depth == 0) tryCurrent(other, prov, 1) else onFix(null)
                    }
                }
                val other = if (provider == LocationManager.GPS_PROVIDER) LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER
                tryCurrent(provider, other, 0)
            } else {
                val lk = lastKnown(lm)
                if (lk != null) applyLocation(lk, R.string.source_gps)
                if (needFetch() || (lk != null && saved != lk)) fetch()
            }
        } catch (_: SecurityException) {
            applyLocation(if (hasSaved) saved else null, if (hasSaved) R.string.source_saved else R.string.source_fallback)
            if (needFetch()) fetch()
        }
    }

    override fun onRequestPermissionsResult(req: Int, perms: Array<out String>, grants: IntArray) {
        super.onRequestPermissionsResult(req, perms, grants)
        // Izin baru tiba setelah onCreate: selalu locate() (tanpa izin lokasi ia pakai lokasi tersimpan/fallback dan tetap fetch).
        if (req != 1) return
        locate()
    }

    /** Satu tempat untuk teks status + aksi ketuk (coba lagi / izin notif / izin exact alarm). */
    private fun updateStatus(ok: Boolean) {
        lastFetchOk = ok
        val notifOff = Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        val exactOff = Build.VERSION.SDK_INT >= 31 &&
            !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        val failed = !ok && timesCache.isEmpty()
        val base = getString(when {
            failed -> R.string.status_failed
            notifOff && exactOff -> R.string.status_both_off
            notifOff -> R.string.status_notif_off
            exactOff -> R.string.status_exact_off
            !ok -> R.string.status_offline
            else -> R.string.status_ok
        })
        // Sebutkan sumber lokasi di baris status: user harus bisa tahu jadwalnya dari daerahnya atau dari fallback Jakarta.
        status.text = if (locSourceRes != 0) "$base · ${getString(locSourceRes)}" else base
        val action: (() -> Unit)? = when {
            failed -> { { status.text = getString(R.string.status_loading); fetch() } }
            exactOff -> { { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) } }
            notifOff -> { { startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) } }
            else -> null
        }
        if (action != null) {
            status.setOnClickListener { action() }
            status.isClickable = true
        } else {
            status.setOnClickListener(null)
            status.isClickable = false
        }
    }

    private fun fetch() {
        if (fetching || isFinishing) return // cegah spam tap = thread network ganda
        fetching = true; lastFetchAt = System.currentTimeMillis()
        fetchAttempted = true
        val ctx = applicationContext
        Prayer.fetchFresh(ctx, lat, lon, saveLocation = locFromGps) { ok ->
            runOnUiThread {
                fetching = false
                if (isFinishing) return@runOnUiThread
                if (dirtyLoc) { dirtyLoc = false; fetch(); return@runOnUiThread }
                timesCache = Prayer.load(ctx)
                if (timesCache.isNotEmpty()) render(timesCache)
                updateStatus(ok)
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
        list.removeAllViews()
        avail.forEach { name ->
            val time = times[name]!!
            val isNext = name == next
            // Semua waktu lewat = next adalah Subuh besok; baris lain yang jamnya sudah lewat tetap diredupkan.
            val past = !isNext && Prayer.at(time) < nowMs
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding((18 * d).toInt(), (15 * d).toInt(), (18 * d).toInt(), (15 * d).toInt())
                if (isNext) background = box(tintColor, 14f).apply {
                    val lp = LinearLayout.LayoutParams(-1, -2); lp.setMargins((8 * d).toInt(), 0, (8 * d).toInt(), 0); layoutParams = lp
                }
            }
            val nameTv = tv(15, if (past) sub else ink, isNext).apply { text = Prayer.label(name); if (!isNext) typeface = tfRegular; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
            val timeTv = tv(15, if (isNext) gold else if (past) sub else ink, isNext).apply {
                text = Prayer.normalize(time); if (!isNext) typeface = tfMedium
                if (isNext) setTextColor(gold)
            }
            row.addView(nameTv)
            row.addView(timeTv)
            list.addView(row)
            if (name != avail.last()) list.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(-1, (1 * d).toInt()).apply { setMargins((18 * d).toInt(), 0, (18 * d).toInt(), 0) }
                setBackgroundColor(borderColor)
            })
        }
        updateCountdown()
    }

    private fun updateCountdown() {
        val times = timesCache; if (times.isEmpty()) return
        val nowMs = System.currentTimeMillis()
        val (name, atMs, tomorrow) = Prayer.nextPrayer(times, nowMs) ?: return
        heroName.text = getString(R.string.hero_next, Prayer.label(name).uppercase())
        heroTime.text = Prayer.normalize(times[name] ?: "")
        val diff = atMs - nowMs
        heroCount.text = getString(R.string.hero_countdown, diff / 3600000, (diff / 60000) % 60, (diff / 1000) % 60,
            if (tomorrow) getString(R.string.countdown_tomorrow) else "")
        // Fraksi waktu yang sudah berlalu sejak sholat sebelumnya (semalam bila semua hari ini sudah lewat).
        val valid = Prayer.names.mapNotNull { n -> times[n]?.let { Prayer.at(it) }?.takeIf { it >= 0 }?.let { n to it } }
        val prevMs = valid.filter { it.second <= nowMs }.maxByOrNull { it.second }?.second
            ?: valid.maxByOrNull { it.second }?.let { Prayer.at(times[it.first] ?: return, -1) } ?: atMs
        val span = (atMs - prevMs).coerceAtLeast(1)
        heroBar.fraction = 1f - diff.toFloat() / span
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) accel = e.values.clone()
        if (e.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) magnet = e.values.clone()
        val a = accel ?: return; val m = magnet ?: return
        if (!SensorManager.getRotationMatrix(rotMatrix, null, a, m)) return
        // Layar diputar (landscape) = sumbu sensor ikut diputar; tanpa remap azimuth meleset ~90°.
        val axisX: Int; val axisY: Int
        when (displayRotation()) {
            android.view.Surface.ROTATION_90 -> { axisX = SensorManager.AXIS_Y; axisY = SensorManager.AXIS_MINUS_X }
            android.view.Surface.ROTATION_180 -> { axisX = SensorManager.AXIS_MINUS_X; axisY = SensorManager.AXIS_MINUS_Y }
            android.view.Surface.ROTATION_270 -> { axisX = SensorManager.AXIS_MINUS_Y; axisY = SensorManager.AXIS_X }
            else -> { axisX = SensorManager.AXIS_X; axisY = SensorManager.AXIS_Y }
        }
        if (!SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remapMatrix)) return
        val magnetic = (Math.toDegrees(SensorManager.getOrientation(remapMatrix, orientValues)[0].toDouble()) + 360) % 360
        // Kompas HP mengukur utara magnetik; qibla dihitung dari utara sejati -> tambah deklinasi lokasi.
        val raw = (magnetic + declination + 360) % 360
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
        val side = getString(if (delta > 0) R.string.dir_kanan else R.string.dir_kiri)
        val hint = when {
            compassBad -> getString(R.string.hint_compass_bad)
            ad < 4 -> getString(R.string.hint_aligned)
            ad < 12 -> getString(R.string.hint_near, side, ad)
            else -> getString(R.string.hint_turn, side, ad)
        }
        if (hint != lastHint) { lastHint = hint; qiblaHint.text = hint } // sensor ~50Hz; teks hanya berubah bila derajat berubah
    }

    private fun displayRotation(): Int =
        if (Build.VERSION.SDK_INT >= 30) display?.rotation ?: android.view.Surface.ROTATION_0
        else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {
        compassBad = a == SensorManager.SENSOR_STATUS_UNRELIABLE || a == SensorManager.SENSOR_STATUS_NO_CONTACT
    }
}

/** Ring progres melingkar untuk Tasbih. */
class TasbihRingView(ctx: android.content.Context, activeColor: Int, trackColor: Int) : View(ctx) {
    var fraction: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    private val stroke = 8f * ctx.resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = stroke; color = trackColor
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = activeColor
    }
    private val bounds = RectF()
    override fun onDraw(c: Canvas) {
        val pad = stroke / 2f + 2f
        bounds.set(pad, pad, width - pad, height - pad)
        c.drawOval(bounds, track)
        if (fraction > 0f) c.drawArc(bounds, -90f, 360f * fraction, false, arc)
    }
}

/** Garis progres tipis di hero: fraksi waktu menuju sholat berikutnya. Preallocated, tanpa alokasi di onDraw. */
class ThinBar(ctx: android.content.Context) : View(ctx) {
    var fraction: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DFC07D") }
    override fun onDraw(c: Canvas) {
        val h = height.toFloat(); val r = h / 2f
        c.drawRoundRect(0f, 0f, width.toFloat(), h, r, r, track)
        val w = width * fraction
        if (w > 0f) c.drawRoundRect(0f, 0f, w, h, r, r, fill)
    }
}

/** Ornamen bulan sabit emas kecil untuk hero. */
class CrescentView(ctx: android.content.Context) : View(ctx) {
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DFC07D") }
    private val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D5641") }
    private val star = Path() // dipakai ulang tiap frame: tanpa alokasi di onDraw
    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = height * 0.42f
        c.drawCircle(cx, cy, r, goldPaint)
        c.drawCircle(cx + r * 0.45f, cy - r * 0.25f, r * 0.82f, cutPaint)
        // Bintang empat sudut kecil di ujung bulan.
        val sx = cx + r * 0.95f; val sy = cy - r * 0.85f; val s = r * 0.20f
        star.reset()
        star.moveTo(sx, sy - s); star.quadTo(sx, sy, sx + s, sy); star.quadTo(sx, sy, sx, sy + s)
        star.quadTo(sx, sy, sx - s, sy); star.quadTo(sx, sy, sx, sy - s); star.close()
        c.drawPath(star, goldPaint)
    }
}

/** Dial kompas: ring emas, tick 15°, label arah mata angin berputar mengikuti azimuth, penanda Ka'bah di bearing kiblat. */
class CompassView(ctx: android.content.Context) : View(ctx) {
    var azimuthDeg = 0f; var qiblaDeg = 295f; var aligned = false
    private val d = ctx.resources.displayMetrics.density
    private val dark = (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    private val displayTf = ctx.resources.getFont(R.font.manrope_medium)
    // Semua Paint/Path dibuat sekali; onDraw jalan ~50Hz jadi tidak boleh alokasi (lint DrawAllocation).
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(if (dark) "#22352A" else "#FFFFFF") }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f * d }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f * d; color = Color.parseColor(if (dark) "#3A4A41" else "#C3CAD2") }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor(if (dark) "#9CA3AF" else "#6B7280"); textAlign = Paint.Align.CENTER; textSize = 13f * d; typeface = displayTf
    }
    private val kaabaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111827") }
    private val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBBF24") }
    private val triPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tri = Path()
    private val gold = Color.parseColor(if (dark) "#DFC07D" else "#B38A3E")
    private val muted = Color.parseColor(if (dark) "#96A59D" else "#5E6B64")
    private val ringIdle = Color.parseColor(if (dark) "#2E4339" else "#D6D1C4")
    private val dirs = arrayOf("U", "T", "S", "B")

    override fun onDraw(c: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(width, height) / 2f - 12 * d
        c.drawCircle(cx, cy, r, fillPaint)
        ringPaint.color = if (aligned) gold else ringIdle
        c.drawCircle(cx, cy, r, ringPaint)
        val ringColor = if (aligned) gold else muted
        c.save(); c.rotate(-azimuthDeg, cx, cy)
        for (deg in 0 until 360 step 15) {
            val rad = Math.toRadians(deg.toDouble()); val long = deg % 90 == 0
            val r1 = r - (if (long) 14 * d else 9 * d)
            c.drawLine(cx + (sin(rad) * r1).toFloat(), cy - (cos(rad) * r1).toFloat(),
                cx + (sin(rad) * r).toFloat(), cy - (cos(rad) * r).toFloat(), tickPaint)
        }
        dirs.forEachIndexed { i, label ->
            val rad = Math.toRadians((i * 90).toDouble()); val rl = r - 33 * d
            c.drawText(label, cx + (sin(rad) * rl).toFloat(), cy - (cos(rad) * rl).toFloat() + 4 * d, labelPaint)
        }
        // Penanda Ka'bah di lingkar luar agar tidak bertumpuk dengan huruf U/T/S/B.
        val q = Math.toRadians(qiblaDeg.toDouble()); val rq = r - 12 * d
        val qx = cx + (sin(q) * rq).toFloat(); val qy = cy - (cos(q) * rq).toFloat()
        c.save(); c.translate(qx, qy); c.rotate(qiblaDeg)
        val s = 9.5f * d
        c.drawRoundRect(-s, -s, s, s, 2.5f * d, 2.5f * d, kaabaPaint)
        c.drawRect(-s, -s * 0.55f, s, -s * 0.1f, bandPaint)
        c.restore()
        c.restore()
        // Penanda atas tetap: segitiga emas = arah hadap HP sekarang.
        tri.reset()
        tri.moveTo(cx, cy - r - 2 * d); tri.lineTo(cx - 7 * d, cy - r - 14 * d); tri.lineTo(cx + 7 * d, cy - r - 14 * d); tri.close()
        triPaint.color = ringColor
        c.drawPath(tri, triPaint)
        dotPaint.color = ringColor
        c.drawCircle(cx, cy, 5 * d, dotPaint)
    }
}
