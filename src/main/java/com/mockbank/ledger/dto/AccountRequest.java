package com.mockbank.ledger.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AccountRequest {
    @NotBlank(message = "User ID is required")
    private String userId;

    @NotBlank(message = "Account Type is required")
    private String type; // CHECKING, SAVINGS

    @NotBlank(message = "Currency is required")
    private String currency; // USD, EUR
}
