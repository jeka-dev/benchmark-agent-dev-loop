package com.example.weather

class FakeCitiesStore(var saved: List<City> = emptyList()) : CitiesStore {

    override suspend fun load() = saved

    override suspend fun save(cities: List<City>) {
        saved = cities
    }
}
