package app;

/** A book, as exposed by the API. */
record BookDto(long id, String title, String author, boolean available) {
}
