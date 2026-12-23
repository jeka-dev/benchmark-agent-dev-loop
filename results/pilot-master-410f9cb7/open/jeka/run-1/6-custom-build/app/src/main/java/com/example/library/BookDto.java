package com.example.library;

/** A book, as returned by the API. */
public record BookDto(long id, String title, String author, boolean available) {
}
