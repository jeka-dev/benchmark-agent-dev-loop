package com.example.weather

class MemoryCityStore : CityStore {

    var saved: List<City> = emptyList()

    override suspend fun load() = saved

    override suspend fun save(cities: List<City>) {
        saved = cities
    }
}
