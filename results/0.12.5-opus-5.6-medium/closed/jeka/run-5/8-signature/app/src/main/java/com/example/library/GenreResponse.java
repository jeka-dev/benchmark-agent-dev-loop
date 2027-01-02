package com.example.library;

/** {@code minAge} is null when there is no minimum age. */
public record GenreResponse(String code, String label, int shelf, Integer minAge) {

    static GenreResponse of(Genre genre) {
        return new GenreResponse(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
    }
}
