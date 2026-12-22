package com.example.library;

/** A book, as exposed by the API. */
public record BookDto(Long id, String title, String author, boolean available) {
}
