package com.example.library;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A book to create, from JSON or CSV. */
public record NewBook(@NotBlank @Size(max = 255) String title, @NotBlank @Size(max = 255) String author) {
}
