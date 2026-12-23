package com.example.library.genre;

/** {@code minAge} is null when the genre has no minimum age. */
public record GenreResponse(String code, String label, int shelf, Integer minAge) {
}
