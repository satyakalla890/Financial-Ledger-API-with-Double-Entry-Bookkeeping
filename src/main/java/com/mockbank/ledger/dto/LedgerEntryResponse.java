package com.mockbank.ledger.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class LedgerEntryResponse {
    private Long id;
    private Long transactionId;
    private String entryType;
    private BigDecimal amount;
    private LocalDateTime createdAt;
}
