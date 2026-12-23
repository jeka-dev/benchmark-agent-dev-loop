package com.example.library.book;

public record BookResponse(Long id, String title, String author, boolean available) {

    static BookResponse of(Book book) {
        return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.isAvailable());
    }

}
