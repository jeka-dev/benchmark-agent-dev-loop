package com.example.split

import com.example.core.centsOf

/** The cents that each one pays, rounded up, or null when what is typed is not valid. */
fun share(amount: String, people: String): Long? {
    val cents = centsOf(amount) ?: return null
    val count = people.trim().toIntOrNull()?.takeIf { it > 0 } ?: return null
    return (cents + count - 1) / count
}
