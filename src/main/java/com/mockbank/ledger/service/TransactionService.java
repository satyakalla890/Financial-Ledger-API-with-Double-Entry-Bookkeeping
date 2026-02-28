package com.mockbank.ledger.service;

import com.mockbank.ledger.dto.DepositWithdrawalRequest;
import com.mockbank.ledger.dto.TransactionResponse;
import com.mockbank.ledger.dto.TransferRequest;
import com.mockbank.ledger.exception.InsufficientFundsException;
import com.mockbank.ledger.exception.InvalidTransactionException;
import com.mockbank.ledger.exception.ResourceNotFoundException;
import com.mockbank.ledger.model.*;
import com.mockbank.ledger.repository.AccountRepository;
import com.mockbank.ledger.repository.BankTransactionRepository;
import com.mockbank.ledger.repository.LedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class TransactionService {

        private final AccountRepository accountRepository;
        private final BankTransactionRepository transactionRepository;
        private final LedgerEntryRepository ledgerEntryRepository;

        @Transactional(isolation = Isolation.REPEATABLE_READ)
        public TransactionResponse executeTransfer(TransferRequest request) {
                if (request.getSourceAccountId().equals(request.getDestinationAccountId())) {
                        throw new InvalidTransactionException("Source and destination accounts must be different.");
                }

                // Always lock accounts in a consistent order to prevent deadlocks
                Long firstAuthId = Math.min(request.getSourceAccountId(), request.getDestinationAccountId());
                Long secondAuthId = Math.max(request.getSourceAccountId(), request.getDestinationAccountId());

                Account firstAccount = accountRepository.findByIdForUpdate(firstAuthId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Account not found with ID: " + firstAuthId));
                Account secondAccount = accountRepository.findByIdForUpdate(secondAuthId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Account not found with ID: " + secondAuthId));

                Account sourceAccount = request.getSourceAccountId().equals(firstAuthId) ? firstAccount : secondAccount;
                Account destinationAccount = request.getDestinationAccountId().equals(firstAuthId) ? firstAccount
                                : secondAccount;

                if (!sourceAccount.getCurrency().equals(destinationAccount.getCurrency())) {
                        throw new InvalidTransactionException("Cross-currency transfers are not supported yet.");
                }

                BigDecimal sourceBalance = getBalance(sourceAccount.getId());
                if (sourceBalance.compareTo(request.getAmount()) < 0) {
                        throw new InsufficientFundsException("Insufficient funds for transfer.");
                }

                BankTransaction transaction = BankTransaction.builder()
                                .type(TransactionType.TRANSFER)
                                .sourceAccount(sourceAccount)
                                .destinationAccount(destinationAccount)
                                .amount(request.getAmount())
                                .currency(sourceAccount.getCurrency())
                                .status(TransactionStatus.COMPLETED)
                                .description(request.getDescription())
                                .build();
                transaction = transactionRepository.save(transaction);

                LedgerEntry debitEntry = LedgerEntry.builder()
                                .account(sourceAccount)
                                .transaction(transaction)
                                .entryType(EntryType.DEBIT)
                                .amount(request.getAmount())
                                .build();

                LedgerEntry creditEntry = LedgerEntry.builder()
                                .account(destinationAccount)
                                .transaction(transaction)
                                .entryType(EntryType.CREDIT)
                                .amount(request.getAmount())
                                .build();

                ledgerEntryRepository.save(debitEntry);
                ledgerEntryRepository.save(creditEntry);

                return mapToResponse(transaction);
        }

        @Transactional(isolation = Isolation.REPEATABLE_READ)
        public TransactionResponse simulateDeposit(Long accountId, DepositWithdrawalRequest request) {
                Account account = accountRepository.findByIdForUpdate(accountId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Account not found with ID: " + accountId));

                BankTransaction transaction = BankTransaction.builder()
                                .type(TransactionType.DEPOSIT)
                                .destinationAccount(account)
                                .amount(request.getAmount())
                                .currency(account.getCurrency())
                                .status(TransactionStatus.COMPLETED)
                                .description(request.getDescription())
                                .build();
                transaction = transactionRepository.save(transaction);

                LedgerEntry creditEntry = LedgerEntry.builder()
                                .account(account)
                                .transaction(transaction)
                                .entryType(EntryType.CREDIT)
                                .amount(request.getAmount())
                                .build();

                ledgerEntryRepository.save(creditEntry);

                return mapToResponse(transaction);
        }

        @Transactional(isolation = Isolation.REPEATABLE_READ)
        public TransactionResponse simulateWithdrawal(Long accountId, DepositWithdrawalRequest request) {
                Account account = accountRepository.findByIdForUpdate(accountId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "Account not found with ID: " + accountId));

                BigDecimal currentBalance = getBalance(accountId);
                if (currentBalance.compareTo(request.getAmount()) < 0) {
                        throw new InsufficientFundsException("Insufficient funds for withdrawal.");
                }

                BankTransaction transaction = BankTransaction.builder()
                                .type(TransactionType.WITHDRAWAL)
                                .sourceAccount(account)
                                .amount(request.getAmount())
                                .currency(account.getCurrency())
                                .status(TransactionStatus.COMPLETED)
                                .description(request.getDescription())
                                .build();
                transaction = transactionRepository.save(transaction);

                LedgerEntry debitEntry = LedgerEntry.builder()
                                .account(account)
                                .transaction(transaction)
                                .entryType(EntryType.DEBIT)
                                .amount(request.getAmount())
                                .build();

                ledgerEntryRepository.save(debitEntry);

                return mapToResponse(transaction);
        }

        private BigDecimal getBalance(Long accountId) {
                BigDecimal balance = ledgerEntryRepository.calculateBalanceByAccountId(accountId);
                return balance != null ? balance : BigDecimal.ZERO;
        }

        private TransactionResponse mapToResponse(BankTransaction transaction) {
                return TransactionResponse.builder()
                                .id(transaction.getId())
                                .type(transaction.getType().name())
                                .sourceAccountId(transaction.getSourceAccount() != null
                                                ? transaction.getSourceAccount().getId()
                                                : null)
                                .destinationAccountId(
                                                transaction.getDestinationAccount() != null
                                                                ? transaction.getDestinationAccount().getId()
                                                                : null)
                                .amount(transaction.getAmount())
                                .currency(transaction.getCurrency())
                                .status(transaction.getStatus().name())
                                .description(transaction.getDescription())
                                .createdAt(transaction.getCreatedAt())
                                .build();
        }
}
