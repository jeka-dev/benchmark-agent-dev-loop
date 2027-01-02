package com.example.library;

/** A genre, as returned by the API. The minimum age is null when there is none. */
public record GenreDto(String code, String label, int shelf, Integer minAge) {

    static GenreDto of(Genre genre) {
        return new GenreDto(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
    }
}
