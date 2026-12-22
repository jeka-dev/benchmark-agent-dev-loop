package com.example.library.loan;

import jakarta.validation.constraints.NotBlank;

public record CreateLoanRequest(@NotBlank String borrower) {
}
