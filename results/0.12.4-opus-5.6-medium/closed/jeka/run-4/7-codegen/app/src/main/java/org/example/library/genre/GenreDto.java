package org.example.library.genre;

/** A genre, as returned by the API. */
public record GenreDto(String code, String label, int shelf, Integer minAge) {

    static GenreDto of(Genre genre) {
        return new GenreDto(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
    }
}
