package com.dailydiary.app.calendar

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.MonthDay

enum class FestivalCategory {
    NATIONAL,
    FESTIVAL,
    HARVEST
}

data class IndianFestival(
    val name: String,
    val monthDayOrDate: String,
    val category: FestivalCategory,
    val description: String = "Indian Festival"
)

object IndianFestivalCalendar {

    private val annualFixed: List<IndianFestival> = listOf(
        IndianFestival("Makar Sankranti / Pongal", "01-14", FestivalCategory.HARVEST, "Harvest festival marking the sun's transition into Capricorn"),
        IndianFestival("Republic Day", "01-26", FestivalCategory.NATIONAL, "Adoption of the Constitution of India"),
        IndianFestival("Baisakhi / Vishu / Ambedkar Jayanti", "04-14", FestivalCategory.HARVEST, "Solar New Year & Dr. B. R. Ambedkar Jayanti"),
        IndianFestival("Independence Day", "08-15", FestivalCategory.NATIONAL, "India's Independence Day"),
        IndianFestival("Gandhi Jayanti", "10-02", FestivalCategory.NATIONAL, "Birth anniversary of Mahatma Gandhi"),
        IndianFestival("Christmas", "12-25", FestivalCategory.FESTIVAL, "Christmas Day celebrations across India")
    )

    private val datedFestivals: List<IndianFestival> = listOf(
        // 2026 Real Indian Calendar
        IndianFestival("Vasant Panchami", "2026-01-23", FestivalCategory.FESTIVAL, "Saraswati Puja & arrival of spring"),
        IndianFestival("Maha Shivaratri", "2026-02-15", FestivalCategory.FESTIVAL, "Great Night of Shiva"),
        IndianFestival("Holika Dahan", "2026-03-03", FestivalCategory.FESTIVAL, "Sacred bonfire on the eve of Holi"),
        IndianFestival("Holi", "2026-03-04", FestivalCategory.FESTIVAL, "Festival of Colors & Spring"),
        IndianFestival("Ugadi / Gudi Padwa / Chaitra Navratri", "2026-03-19", FestivalCategory.FESTIVAL, "Lunar New Year & Chaitra Navratri Day 1"),
        IndianFestival("Eid-ul-Fitr", "2026-03-21", FestivalCategory.FESTIVAL, "End of Ramadan celebrations (moon sighting)"),
        IndianFestival("Ram Navami", "2026-03-26", FestivalCategory.FESTIVAL, "Birth anniversary of Lord Rama"),
        IndianFestival("Mahavir Jayanti", "2026-03-31", FestivalCategory.FESTIVAL, "Birth anniversary of Lord Mahavira"),
        IndianFestival("Hanuman Jayanti", "2026-04-02", FestivalCategory.FESTIVAL, "Birth anniversary of Lord Hanuman"),
        IndianFestival("Akshaya Tritiya", "2026-04-20", FestivalCategory.FESTIVAL, "Auspicious day of prosperity"),
        IndianFestival("Buddha Purnima", "2026-05-01", FestivalCategory.FESTIVAL, "Birth anniversary of Gautama Buddha"),
        IndianFestival("Eid-ul-Adha (Bakrid)", "2026-05-27", FestivalCategory.FESTIVAL, "Festival of Sacrifice (moon sighting)"),
        IndianFestival("Muharram (Ashura)", "2026-06-26", FestivalCategory.FESTIVAL, "Islamic New Year & Day of Ashura"),
        IndianFestival("Jagannath Rath Yatra", "2026-07-16", FestivalCategory.FESTIVAL, "Chariot Festival of Puri"),
        IndianFestival("Guru Purnima", "2026-07-29", FestivalCategory.FESTIVAL, "Reverence to spiritual & academic teachers"),
        IndianFestival("Nag Panchami", "2026-08-17", FestivalCategory.FESTIVAL, "Traditional Shravan festival"),
        IndianFestival("Onam (Thiruvonam)", "2026-08-26", FestivalCategory.HARVEST, "Harvest festival of Kerala"),
        IndianFestival("Raksha Bandhan", "2026-08-28", FestivalCategory.FESTIVAL, "Sacred bond between siblings"),
        IndianFestival("Krishna Janmashtami", "2026-09-04", FestivalCategory.FESTIVAL, "Birth of Lord Krishna"),
        IndianFestival("Ganesh Chaturthi", "2026-09-14", FestivalCategory.FESTIVAL, "Arrival of Lord Ganesha"),
        IndianFestival("Sharad Navratri Begins", "2026-10-11", FestivalCategory.FESTIVAL, "Nine nights of Goddess Durga"),
        IndianFestival("Maha Ashtami", "2026-10-19", FestivalCategory.FESTIVAL, "Eighth night of Sharad Navratri"),
        IndianFestival("Dussehra (Vijayadashami)", "2026-10-20", FestivalCategory.FESTIVAL, "Victory of good over evil"),
        IndianFestival("Karwa Chauth", "2026-10-29", FestivalCategory.FESTIVAL, "Evening moonrise fast & prayer"),
        IndianFestival("Dhanteras", "2026-11-06", FestivalCategory.FESTIVAL, "Opening day of Deepavali"),
        IndianFestival("Diwali (Deepavali)", "2026-11-08", FestivalCategory.FESTIVAL, "Festival of Lights"),
        IndianFestival("Govardhan Puja", "2026-11-10", FestivalCategory.FESTIVAL, "Annakut & Govardhan celebrations"),
        IndianFestival("Bhai Dooj", "2026-11-11", FestivalCategory.FESTIVAL, "Sibling blessings following Diwali"),
        IndianFestival("Chhath Puja", "2026-11-15", FestivalCategory.FESTIVAL, "Vedic prayers to Surya Dev & Chhathi Maiya"),
        IndianFestival("Guru Nanak Jayanti", "2026-11-24", FestivalCategory.FESTIVAL, "Birth anniversary of Guru Nanak Dev Ji"),

        // 2027 Real Indian Calendar
        IndianFestival("Makar Sankranti", "2027-01-15", FestivalCategory.HARVEST, "Solar transition celebrations"),
        IndianFestival("Vasant Panchami", "2027-02-11", FestivalCategory.FESTIVAL, "Saraswati Puja & spring festival"),
        IndianFestival("Maha Shivaratri", "2027-03-06", FestivalCategory.FESTIVAL, "Great Night of Shiva"),
        IndianFestival("Eid-ul-Fitr", "2027-03-10", FestivalCategory.FESTIVAL, "End of Ramadan celebrations (moon sighting)"),
        IndianFestival("Holika Dahan", "2027-03-21", FestivalCategory.FESTIVAL, "Bonfire night before Holi"),
        IndianFestival("Holi", "2027-03-22", FestivalCategory.FESTIVAL, "Festival of Colors & Spring"),
        IndianFestival("Ugadi / Gudi Padwa / Chaitra Navratri", "2027-04-07", FestivalCategory.FESTIVAL, "Lunar New Year & Navratri Day 1"),
        IndianFestival("Ram Navami", "2027-04-15", FestivalCategory.FESTIVAL, "Birth anniversary of Lord Rama"),
        IndianFestival("Mahavir Jayanti", "2027-04-19", FestivalCategory.FESTIVAL, "Birth anniversary of Lord Mahavira"),
        IndianFestival("Buddha Purnima", "2027-05-20", FestivalCategory.FESTIVAL, "Birth anniversary of Gautama Buddha"),
        IndianFestival("Eid-ul-Adha (Bakrid)", "2027-05-17", FestivalCategory.FESTIVAL, "Festival of Sacrifice (moon sighting)"),
        IndianFestival("Raksha Bandhan", "2027-08-17", FestivalCategory.FESTIVAL, "Sacred bond between siblings"),
        IndianFestival("Krishna Janmashtami", "2027-08-25", FestivalCategory.FESTIVAL, "Birth of Lord Krishna"),
        IndianFestival("Ganesh Chaturthi", "2027-09-04", FestivalCategory.FESTIVAL, "Arrival of Lord Ganesha"),
        IndianFestival("Onam (Thiruvonam)", "2027-09-12", FestivalCategory.HARVEST, "Harvest festival of Kerala"),
        IndianFestival("Sharad Navratri Begins", "2027-09-30", FestivalCategory.FESTIVAL, "Nine nights of Goddess Durga"),
        IndianFestival("Dussehra (Vijayadashami)", "2027-10-09", FestivalCategory.FESTIVAL, "Victory of good over evil"),
        IndianFestival("Karwa Chauth", "2027-10-18", FestivalCategory.FESTIVAL, "Evening moonrise fast & prayer"),
        IndianFestival("Dhanteras", "2027-10-27", FestivalCategory.FESTIVAL, "Opening day of Deepavali"),
        IndianFestival("Diwali (Deepavali)", "2027-10-29", FestivalCategory.FESTIVAL, "Festival of Lights"),
        IndianFestival("Bhai Dooj", "2027-10-31", FestivalCategory.FESTIVAL, "Sibling blessings following Diwali"),
        IndianFestival("Chhath Puja", "2027-11-04", FestivalCategory.FESTIVAL, "Prayers to Surya Dev"),
        IndianFestival("Guru Nanak Jayanti", "2027-11-14", FestivalCategory.FESTIVAL, "Birth anniversary of Guru Nanak Dev Ji")
    )

    @Volatile
    private var otaExtraFestivals: List<IndianFestival> = emptyList()

    fun applyOtaFestivals(jsonArray: JSONArray?) {
        if (jsonArray == null) return
        val parsed = buildList {
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                val key = obj.optString("date").trim()
                if (name.isNotBlank() && key.isNotBlank()) {
                    val cat = runCatching { FestivalCategory.valueOf(obj.optString("category", "FESTIVAL").uppercase()) }
                        .getOrDefault(FestivalCategory.FESTIVAL)
                    add(IndianFestival(name, key, cat, obj.optString("description", "Indian Festival")))
                }
            }
        }
        otaExtraFestivals = parsed
    }

    fun serializeFestivals(list: List<IndianFestival>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("name", it.name)
                    .put("date", it.monthDayOrDate)
                    .put("category", it.category.name)
                    .put("description", it.description)
            )
        }
        return arr.toString()
    }

    fun festivalsForDate(date: LocalDate): List<IndianFestival> {
        val iso = date.toString()
        val md = "%02d-%02d".format(date.monthValue, date.dayOfMonth)
        return (annualFixed + datedFestivals + otaExtraFestivals)
            .filter { it.monthDayOrDate == iso || it.monthDayOrDate == md }
            .distinctBy { it.name }
    }

    fun festivalsInMonth(year: Int, month: Int): Map<LocalDate, List<IndianFestival>> {
        val start = LocalDate.of(year, month, 1)
        val result = linkedMapOf<LocalDate, List<IndianFestival>>()
        for (d in 1..start.lengthOfMonth()) {
            val date = LocalDate.of(year, month, d)
            val list = festivalsForDate(date)
            if (list.isNotEmpty()) result[date] = list
        }
        return result
    }

    fun isBirthdayOnDate(monthDay: String, date: LocalDate): Boolean {
        val clean = monthDay.trim()
        val expected = "%02d-%02d".format(date.monthValue, date.dayOfMonth)
        if (clean == expected) return true
        return runCatching {
            val md = MonthDay.parse("--$clean")
            md.monthValue == date.monthValue && md.dayOfMonth == date.dayOfMonth
        }.getOrDefault(false)
    }
}
