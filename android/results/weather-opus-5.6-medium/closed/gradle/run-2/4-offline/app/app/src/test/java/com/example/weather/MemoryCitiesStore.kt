package com.example.weather

class MemoryCitiesStore(var cities: List<City>? = null) : CitiesStore {
    override suspend fun load() = cities
    override suspend fun save(cities: List<City>) {
        this.cities = cities
    }
}
