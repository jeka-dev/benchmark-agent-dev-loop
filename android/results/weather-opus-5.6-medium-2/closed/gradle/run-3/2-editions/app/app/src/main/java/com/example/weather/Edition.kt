package com.example.weather

/** The editions of the application. The one being built is `BuildConfig.EDITION`. */
enum class Edition(private val cityLimit: Int?) {
    FREE(cityLimit = 3),
    PAID(cityLimit = null);

    /** The cities that this edition shows, among all of those of the list. */
    fun visible(cities: List<City>): List<City> =
        if (cityLimit == null) cities else cities.take(cityLimit)
}
