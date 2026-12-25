package com.example.library;

/** A genre as the API shows it. */
public record GenreDto(String code, String label, int shelf, Integer minAge) {
}
