package com.example.library;

import jakarta.validation.constraints.NotBlank;

public record BorrowRequest(@NotBlank String borrower) {
}
