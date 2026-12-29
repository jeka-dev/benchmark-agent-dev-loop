package com.example.weather

class MemoryCityStore(var saved: List<City> = emptyList()) : CityStore {
    override suspend fun load() = saved
    override suspend fun save(cities: List<City>) {
        saved = cities
    }
}
