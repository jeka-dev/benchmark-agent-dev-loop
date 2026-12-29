package com.example.weather

/** The editions of the application. Both are in the code of both, so that every build tests the rules of the two. */
enum class Edition(val maxCities: Int) {
    FREE(maxCities = 3),
    PAID(maxCities = Int.MAX_VALUE);

    companion object {
        /** The edition being built: see the flavors in `jeka.properties`. */
        val current: Edition get() = if (BuildConfig.PAID) PAID else FREE
    }
}
