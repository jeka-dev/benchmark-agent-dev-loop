package com.example.library.book;

/** A book as the API shows it. */
public record BookResponse(Long id, String title, String author, boolean available) {
}
