package com.example.weather

class FakeCityStore(var cities: List<City> = emptyList()) : CityStore {

    override suspend fun load() = cities

    override suspend fun save(cities: List<City>) {
        this.cities = cities
    }
}
