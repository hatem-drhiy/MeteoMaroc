package com.meteo.maroc

import android.app.*
import android.os.Bundle
import android.view.View
import android.widget.*
import android.content.res.Configuration
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONObject
import kotlin.math.roundToInt

class Main : Activity() {
    private val cities = "Casablanca,Rabat,Marrakech,Tanger,Fès,Agadir,Meknès,Oujda,Tétouan,Essaouira,Safi,El Jadida,Kénitra,Ifrane,Ouarzazate,Nador,Laâyoune,Dakhla,Béni Mellal,Al Hoceïma,Chefchaouen,Errachidia,Salé,Khouribga,Settat,Taza".split(",")
    private val ar = "الدار البيضاء,الرباط,مراكش,طنجة,فاس,أكادير,مكناس,وجدة,تطوان,الصويرة,آسفي,الجديدة,القنيطرة,إفران,ورزازات,الناظور,العيون,الداخلة,بني ملال,الحسيمة,شفشاون,الرشيدية,سلا,خريبكة,سطات,تازة".split(",")
    private val coords = "33.57,-7.59 34.02,-6.84 31.63,-8.00 35.76,-5.83 34.03,-5 30.42,-9.6 33.89,-5.55 34.68,-1.91 35.57,-5.37 31.51,-9.77 32.3,-9.24 33.23,-8.5 34.26,-6.58 33.53,-5.11 30.92,-6.91 35.17,-2.93 27.15,-13.2 23.68,-15.96 32.34,-6.36 35.25,-3.93 35.17,-5.27 31.93,-4.43 34.04,-6.8 32.88,-6.91 33,-7.62 34.21,-4.01".split(" ")
    private fun weather(c: Int) = when {
        c == 0 -> t("☀️ صافي;☀️ Clair;☀️ Clear")
        c < 3 -> t("🌤️ غيوم متفرقة;🌤️ Éclaircies;🌤️ Partly cloudy")
        c == 3 -> t("☁️ غائم;☁️ Nuageux;☁️ Cloudy")
        c < 50 -> t("🌫️ ضباب;🌫️ Brouillard;🌫️ Fog")
        c >= 95 -> t("⛈️ عواصف;⛈️ Orages;⛈️ Storms")
        c in 71..77 || c >= 85 -> t("❄️ ثلوج;❄️ Neige;❄️ Snow")
        else -> t("🌧️ أمطار;🌧️ Pluie;🌧️ Rain")
    }
    private val prefs by lazy { getPreferences(0) }
    private val language by lazy { prefs.getInt("l", 0) }
    private fun t(s: String) = s.split(";")[language]
    private fun text(id: Int) = findViewById<TextView>(id)
    private var request = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val dark = prefs.getBoolean("d", false)
        val config = Configuration(resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        val context = createConfigurationContext(config)
        setContentView(layoutInflater.cloneInContext(context).inflate(R.layout.activity_main, null))
        val screen = findViewById<ScrollView>(R.id.screen)
        screen.layoutDirection = if (language == 0) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        screen.setOnApplyWindowInsetsListener { v, i ->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom)
            i
        }
        text(R.id.brand).text = "Météo Maroc"
        text(R.id.lang).apply {
            text = t("عربي;FR;EN")
            setOnClickListener {
                showLanguageDialog()
            }
        }
        text(R.id.theme).apply {
            text = if (dark) "☀" else "☾"
            setOnClickListener {
                prefs.edit().putBoolean("d", !dark).apply()
                recreate()
            }
        }
        val names = if (language == 0) ar else cities
        var city = prefs.getInt("c", 0)
        fun update() {
            text(R.id.city).text = names[city] + "  ▾"
            load(city)
        }
        text(R.id.city).setOnClickListener {
            showCityDialog(names, city) { selected ->
                city = selected
                prefs.edit().putInt("c", selected).apply()
                update()
            }
        }
        text(R.id.refresh).apply {
            text = "↻"
            setOnClickListener { update() }
        }
        text(R.id.credit).apply {
            text = "Weather data by Open-Meteo.com ↗"
            setOnClickListener {
                val uri = android.net.Uri.parse("https://open-meteo.com/")
                runCatching { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
            }
        }
        update()
    }


    private fun showLanguageDialog() {
        val options = arrayOf("العربية", "Français", "English")
        AlertDialog.Builder(this)
            .setTitle(t("اختار اللغة;Choisir la langue;Choose language"))
            .setSingleChoiceItems(options, language) { dialog, which ->
                prefs.edit().putInt("l", which).apply()
                dialog.dismiss()
                recreate()
            }
            .setNegativeButton(t("إلغاء;Annuler;Cancel"), null)
            .show()
    }

    private fun showCityDialog(items: List<String>, selected: Int, onSelected: (Int) -> Unit) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 0, 24, 0)
        }
        val search = EditText(this).apply {
            hint = t("قلب على المدينة;Rechercher une ville;Search city")
            isSingleLine = true
            setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0)
        }
        val list = ListView(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_single_choice, items.toMutableList())
        list.adapter = adapter
        list.choiceMode = ListView.CHOICE_MODE_SINGLE
        list.setItemChecked(selected, true)
        content.addView(search, LinearLayout.LayoutParams(-1, 56))
        content.addView(list, LinearLayout.LayoutParams(-1, 420))
        val dialog = AlertDialog.Builder(this)
            .setTitle(t("اختار المدينة;Choisir la ville;Choose city"))
            .setView(content)
            .setNegativeButton(t("إلغاء;Annuler;Cancel"), null)
            .create()
        list.setOnItemClickListener { _, _, position, _ ->
            val visibleName = adapter.getItem(position) ?: return@setOnItemClickListener
            onSelected(items.indexOf(visibleName))
            dialog.dismiss()
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                adapter.filter.filter(s)
            }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        dialog.show()
    }

    private fun load(city: Int) {
        val token = ++request
        val key = "data$city"
        val status = text(R.id.status)
        val week = findViewById<LinearLayout>(R.id.week)
        val current = findViewById<View>(R.id.current)
        current.visibility = View.GONE
        week.removeAllViews()
        text(R.id.heading).text = ""
        status.text = t("جاري التحديث…;Actualisation…;Updating…")
        val (lat, lon) = coords[city].split(",")
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=Africa%2FCasablanca&forecast_days=7"
        Thread {
            val raw = runCatching {
                URL(url).openConnection().apply {
                    connectTimeout = 10000
                    readTimeout = 12000
                }.getInputStream().bufferedReader().use { it.readText() }
            }.getOrNull()
            runOnUiThread {
                if (token != request || isDestroyed || isFinishing) return@runOnUiThread
                runCatching {
                    val data = JSONObject(raw ?: prefs.getString(key, "").orEmpty())
                    val now = data.getJSONObject("current")
                    val daily = data.getJSONObject("daily")
                    val fmt = DateTimeFormatter.ofPattern("EEE d", Locale(t("ar;fr;en")))
                    val rows = (0..6).map { i ->
                        val row = layoutInflater.cloneInContext(week.context).inflate(R.layout.day, week, false)
                        fun cell(id: Int) = row.findViewById<TextView>(id)
                        fun degree(field: String) = daily.getJSONArray(field).getDouble(i).roundToInt()
                        cell(R.id.day).text = LocalDate.parse(daily.getJSONArray("time").getString(i)).format(fmt)
                        cell(R.id.icon).text = weather(daily.getJSONArray("weather_code").getInt(i)).substringBefore(" ")
                        val p = daily.getJSONArray("precipitation_probability_max").optInt(i,-1)
                        cell(R.id.rain).text = if (p < 0) "—" else "💧 $p%"
                        cell(R.id.range).text = "${degree("temperature_2m_min")}° / ${degree("temperature_2m_max")}°"
                        row
                    }
                    text(R.id.sky).text = weather(now.getInt("weather_code"))
                    text(R.id.temp).text = "${now.getDouble("temperature_2m").roundToInt()}°C"
                    text(R.id.details).text = t("الرطوبة ;Humidité ;Humidity ") +
                        now.getInt("relative_humidity_2m") + "%   ·   " + t("الرياح ;Vent ;Wind ") +
                        now.getDouble("wind_speed_10m").roundToInt() + t(" كم/س; km/h; km/h")
                    status.text = (if (raw == null) t("محفوظ · ;En cache · ;Saved · ") else "") +
                        now.getString("time").replace("T"," · ")
                    current.visibility = View.VISIBLE
                    text(R.id.heading).text = t("توقعات ٧ أيام;Sur 7 jours;7-day forecast")
                    rows.forEach { week.addView(it) }
                    if (raw != null) prefs.edit().putString(key,raw).apply()
                }.onFailure {
                    status.text = t("تعذر التحديث، اضغط ↻;Connexion impossible. Touchez ↻;Unable to update. Tap ↻")
                }
            }
        }.start()
    }
}
