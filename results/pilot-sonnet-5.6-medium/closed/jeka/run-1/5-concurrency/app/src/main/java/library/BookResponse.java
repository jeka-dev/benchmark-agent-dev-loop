package library;

/** What the API shows of a book. */
record BookResponse(long id, String title, String author, boolean available) {
}
