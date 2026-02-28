package com.mockbank.ledger.repository;

import com.mockbank.ledger.model.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByAccountIdOrderByCreatedAtAsc(Long accountId);

    @Query("SELECT COALESCE(SUM(CASE WHEN e.entryType = com.mockbank.ledger.model.EntryType.CREDIT THEN e.amount ELSE (-1 * e.amount) END), 0) FROM LedgerEntry e WHERE e.account.id = :accountId")
    BigDecimal calculateBalanceByAccountId(@Param("accountId") Long accountId);
}
