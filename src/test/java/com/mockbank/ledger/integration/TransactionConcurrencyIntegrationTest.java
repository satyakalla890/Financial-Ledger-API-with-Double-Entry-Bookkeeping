package com.mockbank.ledger.integration;

import com.mockbank.ledger.dto.DepositWithdrawalRequest;
import com.mockbank.ledger.dto.TransferRequest;
import com.mockbank.ledger.model.Account;
import com.mockbank.ledger.model.AccountStatus;
import com.mockbank.ledger.model.AccountType;
import com.mockbank.ledger.repository.AccountRepository;
import com.mockbank.ledger.repository.LedgerEntryRepository;
import com.mockbank.ledger.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
public class TransactionConcurrencyIntegrationTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    private Long sourceAccountId;
    private Long targetAccountId;

    @BeforeEach
    void setup() {
        ledgerEntryRepository.deleteAll();
        accountRepository.deleteAll();

        Account sAccount = Account.builder()
                .userId("u1")
                .type(AccountType.CHECKING)
                .currency("USD")
                .status(AccountStatus.ACTIVE)
                .build();
        sAccount = accountRepository.save(sAccount);
        sourceAccountId = sAccount.getId();

        Account tAccount = Account.builder()
                .userId("u2")
                .type(AccountType.SAVINGS)
                .currency("USD")
                .status(AccountStatus.ACTIVE)
                .build();
        tAccount = accountRepository.save(tAccount);
        targetAccountId = tAccount.getId();

        DepositWithdrawalRequest deposit = new DepositWithdrawalRequest();
        deposit.setAccountId(sourceAccountId);
        deposit.setAmount(BigDecimal.valueOf(1000));
        deposit.setDescription("Initial funding");
        transactionService.simulateDeposit(sourceAccountId, deposit);
    }

    @Test
    void testConcurrentTransfersFromSameAccount() throws InterruptedException {
        int numberOfThreads = 20;
        ExecutorService executorService = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch latch = new CountDownLatch(numberOfThreads);
        AtomicInteger successfulTransfers = new AtomicInteger(0);
        AtomicInteger failedTransfers = new AtomicInteger(0);

        // Attempt to transfer $100 per thread, 20 times. Total requested = $2000.
        // Account only has $1000. Thus, exactly 10 should succeed and 10 should fail.

        for (int i = 0; i < numberOfThreads; i++) {
            executorService.submit(() -> {
                try {
                    TransferRequest request = new TransferRequest();
                    request.setSourceAccountId(sourceAccountId);
                    request.setDestinationAccountId(targetAccountId);
                    request.setAmount(BigDecimal.valueOf(100)); // 100 * 20 = 2000

                    transactionService.executeTransfer(request);
                    successfulTransfers.incrementAndGet();
                } catch (Exception e) {
                    failedTransfers.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();

        assertEquals(10, successfulTransfers.get(),
                "Out of 20 concurrent requests for $100 from an account holding $1000, exactly 10 should succeed.");
        assertEquals(10, failedTransfers.get(),
                "The other 10 transfers should be cleanly failed (InsufficientFundsException/Rollback).");

        BigDecimal sourceBalance = ledgerEntryRepository.calculateBalanceByAccountId(sourceAccountId);
        BigDecimal targetBalance = ledgerEntryRepository.calculateBalanceByAccountId(targetAccountId);

        assertEquals(0, BigDecimal.ZERO.compareTo(sourceBalance), "Source balance should be precisely 0.00.");
        assertEquals(0, BigDecimal.valueOf(1000).compareTo(targetBalance),
                "Target balance should be precisely 1000.00.");
    }
}
