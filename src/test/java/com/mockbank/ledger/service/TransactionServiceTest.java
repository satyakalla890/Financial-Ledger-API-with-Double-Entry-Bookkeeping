package com.mockbank.ledger.service;

import com.mockbank.ledger.dto.TransferRequest;
import com.mockbank.ledger.exception.InsufficientFundsException;
import com.mockbank.ledger.model.Account;
import com.mockbank.ledger.model.AccountStatus;
import com.mockbank.ledger.model.AccountType;
import com.mockbank.ledger.model.BankTransaction;
import com.mockbank.ledger.repository.AccountRepository;
import com.mockbank.ledger.repository.BankTransactionRepository;
import com.mockbank.ledger.repository.LedgerEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TransactionServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private BankTransactionRepository transactionRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @InjectMocks
    private TransactionService transactionService;

    private Account sourceAccount;
    private Account destAccount;

    @BeforeEach
    void setUp() {
        sourceAccount = new Account();
        sourceAccount.setId(1L);
        sourceAccount.setUserId("user-1");
        sourceAccount.setType(AccountType.CHECKING);
        sourceAccount.setCurrency("USD");
        sourceAccount.setStatus(AccountStatus.ACTIVE);

        destAccount = new Account();
        destAccount.setId(2L);
        destAccount.setUserId("user-2");
        destAccount.setType(AccountType.SAVINGS);
        destAccount.setCurrency("USD");
        destAccount.setStatus(AccountStatus.ACTIVE);
    }

    @Test
    void executeTransfer_Success_WithSufficientFunds() {
        TransferRequest request = new TransferRequest();
        request.setSourceAccountId(1L);
        request.setDestinationAccountId(2L);
        request.setAmount(BigDecimal.valueOf(100));
        request.setDescription("Test Payment");

        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destAccount));
        when(ledgerEntryRepository.calculateBalanceByAccountId(1L)).thenReturn(BigDecimal.valueOf(500));
        when(transactionRepository.save(any(BankTransaction.class))).thenAnswer(i -> {
            BankTransaction tx = (BankTransaction) i.getArguments()[0];
            tx.setId(10L);
            return tx;
        });

        assertDoesNotThrow(() -> transactionService.executeTransfer(request));

        verify(ledgerEntryRepository, times(2)).save(any());
        verify(transactionRepository, times(1)).save(any());
    }

    @Test
    void executeTransfer_ThrowsInsufficientFunds_WhenBalanceLowerThanAmount() {
        TransferRequest request = new TransferRequest();
        request.setSourceAccountId(1L);
        request.setDestinationAccountId(2L);
        request.setAmount(BigDecimal.valueOf(1000));
        request.setDescription("Test Out of Bounds");

        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sourceAccount));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(destAccount));
        when(ledgerEntryRepository.calculateBalanceByAccountId(1L)).thenReturn(BigDecimal.valueOf(500));

        assertThrows(InsufficientFundsException.class, () -> transactionService.executeTransfer(request));

        verify(ledgerEntryRepository, never()).save(any());
        verify(transactionRepository, never()).save(any());
    }
}
