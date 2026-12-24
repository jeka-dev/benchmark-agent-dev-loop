package com.example.library;

public record BookResponse(Long id, String title, String author, boolean available) {

    static BookResponse from(Book book) {
        return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
    }
}
