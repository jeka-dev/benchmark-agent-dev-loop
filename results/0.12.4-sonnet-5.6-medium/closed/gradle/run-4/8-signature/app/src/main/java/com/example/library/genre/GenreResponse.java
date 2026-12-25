package com.example.library.genre;

/** A genre as the API shows it. */
public record GenreResponse(String code, String label, int shelf, Integer minAge) {
}
