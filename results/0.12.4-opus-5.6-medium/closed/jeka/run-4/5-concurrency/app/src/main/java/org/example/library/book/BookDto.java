package org.example.library.book;

/** A book, as returned by the API. */
public record BookDto(Long id, String title, String author, boolean available) {
}
