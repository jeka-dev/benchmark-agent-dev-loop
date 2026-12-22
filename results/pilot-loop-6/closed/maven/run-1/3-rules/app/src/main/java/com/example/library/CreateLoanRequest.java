package com.example.library;

import jakarta.validation.constraints.NotBlank;

public record CreateLoanRequest(@NotBlank String borrower) {
}
