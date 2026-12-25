package com.example.library;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BookRequest(
        @NotBlank @Size(max = Book.MAX_TEXT_LENGTH) String title,
        @NotBlank @Size(max = Book.MAX_TEXT_LENGTH) String author) {
}
