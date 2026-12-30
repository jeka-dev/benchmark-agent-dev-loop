package com.example.bookmarks

/** What the user typed, once accepted: trimmed, with a non-blank title and a valid address. */
data class ValidBookmark(val title: String, val address: String)

/** Returns the bookmark to save, or null when the title or the address is not valid. */
fun validateBookmark(title: String, address: String): ValidBookmark? {
    val trimmedTitle = title.trim()
    val trimmedAddress = address.trim()
    return if (trimmedTitle.isNotEmpty() && isValidAddress(trimmedAddress)) {
        ValidBookmark(trimmedTitle, trimmedAddress)
    } else {
        null
    }
}

fun isValidAddress(address: String): Boolean {
    val scheme = SCHEMES.firstOrNull { address.startsWith(it) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** Returns the first web address of a text, without the punctuation of the sentence around it, or null. */
fun findFirstAddress(text: String): String? =
    ADDRESS_CANDIDATE.findAll(text)
        .map { dropSurroundingPunctuation(it.value) }
        .firstOrNull { isValidAddress(it) }

private val SCHEMES = listOf("http://", "https://")

// \p{Z} adds the non-ASCII spaces, that \s ignores on the JVM.
private val ADDRESS_CANDIDATE = Regex("""https?://[^\s\p{Z}<>"]+""")

private fun dropSurroundingPunctuation(candidate: String): String {
    var address = candidate
    while (address.isNotEmpty()) {
        val last = address.last()
        val isPunctuation = when (last) {
            // A closing bracket belongs to the address when it is opened there, as in /wiki/Kotlin_(language)
            ')' -> address.count { it == ')' } > address.count { it == '(' }
            ']' -> address.count { it == ']' } > address.count { it == '[' }
            else -> last in ".,;:!?'”’»…"
        }
        if (!isPunctuation) break
        address = address.dropLast(1)
    }
    return address
}
