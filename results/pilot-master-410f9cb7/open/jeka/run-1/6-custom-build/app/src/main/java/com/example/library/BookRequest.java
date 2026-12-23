package com.example.library;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A book to create. The maximum length is the one of the database columns. */
public record BookRequest(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
}
