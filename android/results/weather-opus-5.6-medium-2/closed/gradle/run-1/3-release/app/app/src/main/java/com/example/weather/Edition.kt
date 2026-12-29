package com.example.weather

/** @property cityLimit how many cities are shown at most; null for all of them. */
enum class Edition(private val cityLimit: Int?) {
    FREE(cityLimit = 3),
    PAID(cityLimit = null);

    /** The cities of the list that this edition shows. */
    fun shown(cities: List<City>): List<City> =
        if (cityLimit == null) cities else cities.take(cityLimit)

    /** Whether the list has cities that this edition does not show. */
    fun hidesSome(cities: List<City>): Boolean =
        cityLimit != null && cities.size > cityLimit
}
