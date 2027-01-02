package com.example.library.genre;

public record GenreResponse(String code, String label, int shelf, Integer minAge) {

    static GenreResponse from(Genre genre) {
        return new GenreResponse(genre.getCode(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
    }
}
