package com.example.library;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record BookRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 255) String author) {
}
