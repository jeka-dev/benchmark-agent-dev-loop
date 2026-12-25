package com.example.library.genre;

public record GenreResponse(String code, String label, int shelf, Integer minAge) {

    // Not a MapStruct mapper: MapStruct doesn't map an enum to an object
    static GenreResponse of(Genre genre) {
        return new GenreResponse(genre.name(), genre.getLabel(), genre.getShelf(), genre.getMinAge());
    }
}
