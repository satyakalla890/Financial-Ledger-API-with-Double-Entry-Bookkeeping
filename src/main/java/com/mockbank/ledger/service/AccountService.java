package com.mockbank.ledger.service;

import com.mockbank.ledger.dto.AccountRequest;
import com.mockbank.ledger.dto.AccountResponse;
import com.mockbank.ledger.dto.LedgerEntryResponse;
import com.mockbank.ledger.exception.ResourceNotFoundException;
import com.mockbank.ledger.model.Account;
import com.mockbank.ledger.model.AccountStatus;
import com.mockbank.ledger.model.AccountType;
import com.mockbank.ledger.repository.AccountRepository;
import com.mockbank.ledger.repository.LedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public AccountResponse createAccount(AccountRequest request) {
        Account account = Account.builder()
                .userId(request.getUserId())
                .type(AccountType.valueOf(request.getType().toUpperCase()))
                .currency(request.getCurrency().toUpperCase())
                .status(AccountStatus.ACTIVE)
                .build();

        Account savedAccount = accountRepository.save(account);

        return mapToResponse(savedAccount, BigDecimal.ZERO);
    }

    public AccountResponse getAccount(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + accountId));

        BigDecimal balance = ledgerEntryRepository.calculateBalanceByAccountId(accountId);
        if (balance == null) {
            balance = BigDecimal.ZERO;
        }

        return mapToResponse(account, balance);
    }

    public List<LedgerEntryResponse> getAccountLedger(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with ID: " + accountId));

        return ledgerEntryRepository.findByAccountIdOrderByCreatedAtAsc(accountId).stream()
                .map(entry -> LedgerEntryResponse.builder()
                        .id(entry.getId())
                        .transactionId(entry.getTransaction().getId())
                        .entryType(entry.getEntryType().name())
                        .amount(entry.getAmount())
                        .createdAt(entry.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    private AccountResponse mapToResponse(Account account, BigDecimal balance) {
        return AccountResponse.builder()
                .id(account.getId())
                .userId(account.getUserId())
                .type(account.getType().name())
                .currency(account.getCurrency())
                .status(account.getStatus().name())
                .balance(balance)
                .createdAt(account.getCreatedAt())
                .build();
    }
}
