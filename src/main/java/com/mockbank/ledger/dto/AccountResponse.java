package com.mockbank.ledger.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class AccountResponse {
    private Long id;
    private String userId;
    private String type;
    private String currency;
    private String status;
    private BigDecimal balance;
    private LocalDateTime createdAt;
}
