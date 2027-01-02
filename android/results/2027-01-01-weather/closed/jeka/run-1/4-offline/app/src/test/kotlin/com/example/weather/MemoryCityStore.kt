package com.example.weather

class MemoryCityStore(var cities: List<City> = emptyList()) : CityStore {

    override suspend fun load(): List<City> = cities

    override suspend fun save(cities: List<City>) {
        this.cities = cities
    }
}
