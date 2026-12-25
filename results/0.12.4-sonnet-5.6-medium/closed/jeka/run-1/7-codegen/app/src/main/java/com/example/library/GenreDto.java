package com.example.library;

public record GenreDto(String code, String label, int shelf, Integer minAge) {

    static GenreDto of(Genre genre) {
        return new GenreDto(genre.name(), genre.label(), genre.shelf(), genre.minAge());
    }
}
