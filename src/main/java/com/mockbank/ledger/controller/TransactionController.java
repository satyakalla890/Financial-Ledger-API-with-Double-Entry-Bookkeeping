package com.mockbank.ledger.controller;

import com.mockbank.ledger.dto.DepositWithdrawalRequest;
import com.mockbank.ledger.dto.TransactionResponse;
import com.mockbank.ledger.dto.TransferRequest;
import com.mockbank.ledger.service.TransactionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService transactionService;

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse executeTransfer(@Valid @RequestBody TransferRequest request) {
        return transactionService.executeTransfer(request);
    }

    @PostMapping("/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse simulateDeposit(@Valid @RequestBody DepositWithdrawalRequest request) {
        return transactionService.simulateDeposit(request.getAccountId(), request);
    }

    @PostMapping("/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse simulateWithdrawal(@Valid @RequestBody DepositWithdrawalRequest request) {
        return transactionService.simulateWithdrawal(request.getAccountId(), request);
    }
}
