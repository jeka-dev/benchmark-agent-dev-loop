package com.example.bookmarks

/** What the user enters, once checked and trimmed: see [validDraft]. */
data class Draft(val title: String, val address: String)

/** The bookmark to save for the content of the two fields, or null when it is not valid. */
fun validDraft(title: String, address: String): Draft? {
    val draft = Draft(title.trim(), address.trim())
    return draft.takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }
}

fun isValidAddress(address: String): Boolean {
    val scheme = SCHEMES.firstOrNull { address.startsWith(it) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/**
 * The first web address of a text, or null when it has none. The punctuation of the sentence
 * around the address is left out.
 */
fun firstWebAddress(text: String): String? =
    ADDRESS_IN_TEXT.findAll(text)
        .map { withoutTrailingPunctuation(it.value) }
        .firstOrNull { isValidAddress(it) }

private fun withoutTrailingPunctuation(address: String): String {
    var end = address.length
    while (end > 0) {
        val last = address[end - 1]
        val opening = BRACKETS[last]
        val isPunctuation = if (opening == null) {
            last in TRAILING_PUNCTUATION
        } else {
            // A closing bracket belongs to the address when it is opened there: /wiki/Kotlin_(island)
            val kept = address.substring(0, end)
            kept.count { it == last } > kept.count { it == opening }
        }
        if (!isPunctuation) break
        end--
    }
    return address.substring(0, end)
}

private val SCHEMES = listOf("http://", "https://")
private val ADDRESS_IN_TEXT = Regex("""https?://[^\s\p{Z}<>"“”«»]+""")
private const val TRAILING_PUNCTUATION = ".,;:!?'’…。，、；：！？"
private val BRACKETS = mapOf(')' to '(', ']' to '[', '}' to '{', '）' to '（', '」' to '「')
