package com.example.weather

/** What the user gets: the free edition shows the first [cityLimit] cities only. */
enum class Edition(private val cityLimit: Int) {
    FREE(3),
    PAID(Int.MAX_VALUE);

    /** The cities to show, out of all the [cities] in the order of the list. */
    fun visible(cities: List<City>): List<City> = cities.take(cityLimit)

    fun hidesSome(cities: List<City>): Boolean = cities.size > cityLimit

    companion object {
        /** The edition of this build. */
        val current: Edition = if (BuildConfig.ALL_CITIES) PAID else FREE
    }
}
