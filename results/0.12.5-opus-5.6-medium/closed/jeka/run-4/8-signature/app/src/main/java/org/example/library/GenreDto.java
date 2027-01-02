package org.example.library;

public record GenreDto(String code, String label, int shelf, Integer minAge) {

    static GenreDto of(Genre genre) {
        return new GenreDto(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
    }
}
