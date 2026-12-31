package com.example.bookmarks

private val VALID_ADDRESS = Regex("""https?://\S+""")

// Brackets and quotes surround an address in a text, they are not part of it.
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s<>"]+""")

/** The bookmark for what was typed, without surrounding spaces, or `null` when it is not valid. */
fun bookmarkOf(title: String, address: String): Bookmark? {
    val trimmedTitle = title.trim()
    val trimmedAddress = address.trim()
    if (trimmedTitle.isEmpty() || !isValidAddress(trimmedAddress)) return null
    return Bookmark(title = trimmedTitle, address = trimmedAddress)
}

fun isValidAddress(address: String): Boolean =
    VALID_ADDRESS.matches(address) && address.none(Char::isWhitespace)

/** The first web address of a text, without the punctuation of the sentence around it, or `null`. */
fun firstWebAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val isPunctuation = when (val last = result.last()) {
            '.', ',', ';', ':', '!', '?', '\'' -> true
            // Kept when opened inside the address, as in https://en.wikipedia.org/wiki/Kotlin_(language)
            ')' -> result.count { it == last } > result.count { it == '(' }
            ']' -> result.count { it == last } > result.count { it == '[' }
            else -> false
        }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}
