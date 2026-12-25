package com.example.library;

/** A genre as exposed by the API. */
public record GenreDto(String code, String label, int shelf, Integer minAge) {

    static GenreDto from(Genre genre) {
        return new GenreDto(genre.name(), genre.label(), genre.shelf(), genre.minAge());
    }
}
