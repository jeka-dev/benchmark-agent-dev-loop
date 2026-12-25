package com.example.library;

/** A book as the API shows it. */
public record BookDto(Long id, String title, String author, boolean available) {
}
