package com.example.bookmarks

/** A bookmark that respects the rules, and is not stored yet. */
data class NewBookmark(val title: String, val address: String)

private val SCHEMES = listOf("http://", "https://")

/** Characters that end an address when it is quoted or put between brackets in a text. */
private const val DELIMITERS = "<>\"“”«»"

/** Punctuation that belongs to the sentence, not to the address, when it comes last. */
private const val TRAILING_PUNCTUATION = ".,;:!?'’…。，、；：！？"

fun isValidAddress(address: String): Boolean =
    SCHEMES.any { address.startsWith(it) && address.length > it.length } &&
        address.none(Char::isWhitespace)

/** The bookmark to store for what was typed, or null when it is not valid. */
fun newBookmark(title: String, address: String): NewBookmark? {
    val bookmark = NewBookmark(title.trim(), address.trim())
    return bookmark.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

/** The first web address found in [text], or null when there is none. */
fun firstWebAddress(text: String): String? {
    var match = text.findAnyOf(SCHEMES)
    while (match != null) {
        val (start, scheme) = match
        val candidate = text.substring(start)
            .takeWhile { !it.isWhitespace() && it !in DELIMITERS }
            .withoutTrailingPunctuation()
        if (isValidAddress(candidate)) return candidate
        match = text.findAnyOf(SCHEMES, start + scheme.length)
    }
    return null
}

/** Closing brackets are kept when the address opens them, as in `/wiki/Kotlin_(island)`. */
private fun String.withoutTrailingPunctuation(): String {
    var result = this
    while (result.isNotEmpty()) {
        val last = result.last()
        val isUnbalanced = when (last) {
            ')' -> result.count { it == ')' } > result.count { it == '(' }
            ']' -> result.count { it == ']' } > result.count { it == '[' }
            else -> false
        }
        if (last !in TRAILING_PUNCTUATION && !isUnbalanced) break
        result = result.dropLast(1)
    }
    return result
}
