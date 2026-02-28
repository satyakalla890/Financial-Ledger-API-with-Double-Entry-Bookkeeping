package com.mockbank.ledger.controller;

import com.mockbank.ledger.dto.AccountRequest;
import com.mockbank.ledger.dto.AccountResponse;
import com.mockbank.ledger.dto.LedgerEntryResponse;
import com.mockbank.ledger.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse createAccount(@Valid @RequestBody AccountRequest request) {
        return accountService.createAccount(request);
    }

    @GetMapping("/{accountId}")
    public AccountResponse getAccount(@PathVariable Long accountId) {
        return accountService.getAccount(accountId);
    }

    @GetMapping("/{accountId}/ledger")
    public List<LedgerEntryResponse> getAccountLedger(@PathVariable Long accountId) {
        return accountService.getAccountLedger(accountId);
    }
}
