package com.example.bookmarks

/** The content of the two fields. */
data class Draft(val title: String, val address: String)

private val WEB_ADDRESS = Regex("""https?://[^\s\p{Z}<>"]+""")

private const val CLOSING_PUNCTUATION = ".,;:!?'’”»…"

private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{')

/** Returns what to save, without leading and trailing spaces, or `null` if the bookmark is invalid. */
fun validBookmark(title: String, address: String): Draft? =
    Draft(title.trim(), address.trim()).takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

fun isValidAddress(address: String): Boolean {
    val scheme = listOf("http://", "https://").find { address.startsWith(it) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** Returns what the fields hold when another application shares a text. */
fun draftOfSharedText(text: String?, subject: String?): Draft =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

/** Returns the first web address of the text, without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    WEB_ADDRESS.findAll(text).map { withoutClosingPunctuation(it.value) }.firstOrNull(::isValidAddress)

private fun withoutClosingPunctuation(address: String): String {
    var result = address
    while (result.isNotEmpty()) {
        val last = result.last()
        val opening = BRACKETS[last]
        // A closing bracket belongs to the address when it is opened there, as in .../Kotlin_(language)
        val isAround = if (opening == null) last in CLOSING_PUNCTUATION
            else result.count { it == last } > result.count { it == opening }
        if (!isAround) break
        result = result.dropLast(1)
    }
    return result
}
