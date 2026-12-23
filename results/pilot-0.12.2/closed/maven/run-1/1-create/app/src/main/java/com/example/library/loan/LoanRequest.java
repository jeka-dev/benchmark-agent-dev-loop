package com.example.library.loan;

import jakarta.validation.constraints.NotBlank;

public record LoanRequest(@NotBlank String borrower) {
}
