package com.example.library.book;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBookRequest(
        @NotBlank @Size(max = Book.MAX_TEXT_LENGTH) String title,
        @NotBlank @Size(max = Book.MAX_TEXT_LENGTH) String author) {
}
