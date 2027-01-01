package com.example.bookmarks

/** What the user typed, or what another application sent. */
data class Draft(val title: String, val address: String)

private val webAddress = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

private val brackets = mapOf(')' to '(', ']' to '[', '}' to '{')

fun isValidAddress(address: String): Boolean {
    val scheme = listOf("http://", "https://").find { address.startsWith(it, ignoreCase = true) } ?: return false
    return address.length > scheme.length && address.none { it.isWhitespace() }
}

/** The draft as it must be saved, or `null` if it is not a valid bookmark. */
fun Draft.toValidOrNull(): Draft? =
    Draft(title.trim(), address.trim()).takeIf { it.title.isNotEmpty() && isValidAddress(it.address) }

/**
 * What identifies a valid address: two addresses with the same key are the same one. The case of the scheme and of the
 * host doesn't count, nor a `/` at the end. The case of the rest does: user, path, query and fragment.
 */
fun addressKey(address: String): String {
    val hostAndRest = address.substringAfter("://")
    val authority = hostAndRest.takeWhile { it !in "/?#" }
    val host = authority.substringAfterLast('@')
    val key = address.substringBefore("://").lowercase() + "://" +
        authority.removeSuffix(host) + host.lowercase() + hostAndRest.removePrefix(authority)
    return key.removeSuffix("/")
}

/**
 * The bookmark to save for [draft], in place of [same], the bookmarks which already have this address. There may be
 * several of them, as the first versions of the application accepted duplicates.
 */
fun bookmarkToSave(draft: Draft, same: List<Bookmark>): Bookmark = Bookmark(
    title = draft.title,
    address = same.maxByOrNull { it.id }?.address ?: draft.address,
    favorite = same.any { it.favorite },
)

/** The bookmarks to show: those that match [search], the favorites first, the newest first in both groups. */
fun List<Bookmark>.shownFor(search: String): List<Bookmark> =
    filter { search.isBlank() || it.title.contains(search, ignoreCase = true) || it.address.contains(search, ignoreCase = true) }
        .sortedWith(compareByDescending<Bookmark> { it.favorite }.thenByDescending { it.id })

/** The draft for a text shared by another application, with its optional subject. */
fun sharedDraft(text: String?, subject: String?): Draft =
    Draft(title = subject.orEmpty().trim(), address = firstWebAddress(text.orEmpty()).orEmpty())

/** The first web address of [text], without the punctuation of the sentence around it. */
fun firstWebAddress(text: String): String? =
    webAddress.findAll(text).map { it.value.withoutTrailingPunctuation() }.firstOrNull(::isValidAddress)

private fun String.withoutTrailingPunctuation(): String {
    var result = this
    while (result.isNotEmpty()) {
        val last = result.last()
        val opening = brackets[last]
        val isPunctuation = last in ".,;:!?'" ||
            // A closing bracket belongs to the address when it is opened there: https://host/Name_(film)
            opening != null && result.count { it == last } > result.count { it == opening }
        if (!isPunctuation) break
        result = result.dropLast(1)
    }
    return result
}
