package com.example.library.genre;

/** {@code minAge} is null when the genre has no minimum age. */
public record GenreResponse(String code, String label, int shelf, Integer minAge) {

    static GenreResponse from(Genre genre) {
        return new GenreResponse(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
    }
}
