package com.example.weather

import kotlinx.coroutines.CompletableDeferred

class FakeCityStore(var cities: List<City> = emptyList()) : CityStore {

    /** When set, [load] waits for it. */
    var loading: CompletableDeferred<Unit>? = null

    override suspend fun load(): List<City> {
        loading?.await()
        return cities
    }

    override suspend fun save(cities: List<City>) {
        this.cities = cities
    }
}
