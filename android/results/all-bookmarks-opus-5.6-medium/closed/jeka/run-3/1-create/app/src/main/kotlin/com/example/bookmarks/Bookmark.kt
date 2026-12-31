package com.example.bookmarks

/** The rules of the application. No Android class here, so that they are tested on the JVM. */
data class Bookmark(val id: Long, val title: String, val address: String)

/** What fills the fields when another application shares a text. */
data class Draft(val title: String, val address: String)

fun isValidAddress(address: String): Boolean {
    val scheme = listOf("http://", "https://").find { address.startsWith(it) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** Returns the list with the new bookmark at first, or `null` if the title or the address is not valid. */
fun List<Bookmark>.plusBookmark(title: String, address: String): List<Bookmark>? {
    val trimmedTitle = title.trim()
    val trimmedAddress = address.trim()
    if (trimmedTitle.isEmpty() || !isValidAddress(trimmedAddress)) return null
    val id = (maxOfOrNull { it.id } ?: 0) + 1
    return listOf(Bookmark(id, trimmedTitle, trimmedAddress)) + this
}

fun List<Bookmark>.minusBookmark(id: Long): List<Bookmark> = filterNot { it.id == id }

fun draftOf(sharedText: String?, subject: String?) = Draft(
    title = subject.orEmpty().trim(),
    address = firstAddressIn(sharedText.orEmpty()).orEmpty(),
)

// \p{Z}: the Unicode spaces, that \s does not include on the JVM
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"]+""")

/** The first web address of a text, without the punctuation of the sentence that surrounds it. */
fun firstAddressIn(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text).map { withoutTrailingPunctuation(it.value) }.firstOrNull(::isValidAddress)

private fun withoutTrailingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val isPunctuation = when (last) {
            // An address may end with a bracket that it opens itself: https://en.wikipedia.org/wiki/Kotlin_(island)
            ')' -> result.count { it == ')' } > result.count { it == '(' }
            ']' -> result.count { it == ']' } > result.count { it == '[' }
            else -> last in ".,;:!?'’”»…"
        }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}
