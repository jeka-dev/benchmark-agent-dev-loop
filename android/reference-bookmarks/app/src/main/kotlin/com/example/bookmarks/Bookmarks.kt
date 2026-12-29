package com.example.bookmarks

data class Bookmark(val title: String, val address: String, val favorite: Boolean = false)

fun isValid(title: String, address: String) = title.isNotBlank() && Regex("https?://\\S+", RegexOption.IGNORE_CASE).matches(address.trim())

fun firstAddress(text: String) = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(text)?.value.orEmpty()

/** The same for two addresses that only differ by the case of the scheme and of the host, or by a last '/'. */
fun key(address: String): String {
    val parts = Regex("([^:]+://[^/?#]*)(.*)").matchEntire(address)!!.groupValues
    return parts[1].lowercase() + parts[2].removeSuffix("/")
}

/** From the oldest to the newest. */
fun save(all: List<Bookmark>, title: String, address: String): List<Bookmark> {
    val (same, others) = all.partition { key(it.address) == key(address.trim()) }
    return others + Bookmark(title.trim(), address.trim(), same.any { it.favorite })
}

fun shown(all: List<Bookmark>, search: String) = all.reversed().sortedByDescending { it.favorite }
    .filter { search.isBlank() || it.title.contains(search.trim(), true) || it.address.contains(search.trim(), true) }

fun toText(all: List<Bookmark>) = all.joinToString("\n") { "${it.favorite} ${it.address} ${it.title}" }

fun fromText(text: String) = text.lines().filter { it.isNotEmpty() }.map {
    val (favorite, address, title) = it.split(" ", limit = 3)
    Bookmark(title, address, favorite.toBoolean())
}
