package com.example.library;

/** A genre as the API returns it. */
public record GenreDto(String code, String label, int shelf, Integer minAge) {
}
