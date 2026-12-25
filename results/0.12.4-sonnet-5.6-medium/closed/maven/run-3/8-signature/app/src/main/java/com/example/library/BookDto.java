package com.example.library;

/** A book as the API returns it. */
public record BookDto(Long id, String title, String author, boolean available) {
}
