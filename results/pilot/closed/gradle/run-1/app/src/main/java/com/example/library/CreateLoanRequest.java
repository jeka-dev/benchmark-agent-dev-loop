package com.example.library;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateLoanRequest(@NotBlank @Size(max = 255) String borrower) {
}
