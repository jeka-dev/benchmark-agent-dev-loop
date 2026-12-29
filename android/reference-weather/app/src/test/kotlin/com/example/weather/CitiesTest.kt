package com.example.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class CitiesTest {
    @Test
    fun parsesAndSorts() = assertEquals(
        listOf("Oslo -4 °C", "Paris –"),
        parse("""[{"name":"Paris","temperature":null,"sky":"rain"},{"name":"Oslo","temperature":-3.6}]""").map { "${it.name} ${it.label()}" }
    )
}
