package com.example.weather

/** The editions of the app, one per flavor of `jeka.properties`. */
enum class Edition(private val maxCities: Int) {
    FREE(maxCities = 3),
    PAID(maxCities = Int.MAX_VALUE);

    /** The cities this edition shows, among all of them. */
    fun shown(cities: List<City>): List<City> = cities.take(maxCities)

    /** Whether some cities are only in the paid version. */
    fun hidesSome(cities: List<City>): Boolean = cities.size > maxCities

    companion object {
        /** The edition this APK was built for. */
        val current: Edition = valueOf(BuildConfig.FLAVOR.uppercase())
    }
}
