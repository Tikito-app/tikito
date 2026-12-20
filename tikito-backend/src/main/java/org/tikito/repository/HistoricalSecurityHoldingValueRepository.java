package org.tikito.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.tikito.dto.security.AggregatedHistoricalSecurityHoldingValueDto;
import org.tikito.entity.security.HistoricalSecurityHoldingValue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface HistoricalSecurityHoldingValueRepository extends JpaRepository<HistoricalSecurityHoldingValue, Long> {
    @Query("""
             select h from HistoricalSecurityHoldingValue h where
                        (:securityIds is null or h.securityId in :securityIds) and
                        ((:accountIds is null and h.accountId is null) or (:accountIds is not null and h.accountId in :accountIds)) and
                        h.userId = :userId and
                        (:startDate is null or h.date >= :startDate)
            """)
    List<HistoricalSecurityHoldingValue> findAllBySecurityAndAccount(long userId, Set<Long> accountIds, Set<Long> securityIds, LocalDate startDate);

    @Modifying
    void deleteAllBySecurityHoldingId(Long securityHoldingId);

    @Modifying
    void deleteByAccountId(long accountId);

    /**
     * Sums the values per date. Without account ids it sums the per security values that are already aggregated over
     * all accounts, so nothing is counted twice.
     */
    @Query("""
             select new org.tikito.dto.security.AggregatedHistoricalSecurityHoldingValueDto(
                        h.date,
                        sum(h.amount * h.price),
                        sum(h.totalDividend),
                        sum(h.totalAdministrativeCosts),
                        sum(h.totalTaxes),
                        sum(h.totalTransactionCosts),
                        sum(h.totalCashInvested),
                        sum(h.totalCashWithdrawn),
                        sum(h.worth),
                        sum(h.maxCashInvested),
                        sum(h.cashOnHand),
                        sum(h.netCashFlow),
                        sum(h.dailyProfit))
             from HistoricalSecurityHoldingValue h where
                        (:securityIds is null or h.securityId in :securityIds) and
                        ((:accountIds is null and h.accountId is null) or (:accountIds is not null and h.accountId in :accountIds)) and
                        h.userId = :userId and
                        (:startDate is null or h.date >= :startDate)
             group by h.date
             order by h.date
            """)
    List<AggregatedHistoricalSecurityHoldingValueDto> aggregateBySecurityAndAccount(long userId, Set<Long> accountIds, Set<Long> securityIds, LocalDate startDate);

    @Query("""
             select new org.tikito.dto.security.AggregatedHistoricalSecurityHoldingValueDto(
                        h.date,
                        sum(h.amount * h.price),
                        sum(h.totalDividend),
                        sum(h.totalAdministrativeCosts),
                        sum(h.totalTaxes),
                        sum(h.totalTransactionCosts),
                        sum(h.totalCashInvested),
                        sum(h.totalCashWithdrawn),
                        sum(h.worth),
                        sum(h.maxCashInvested),
                        sum(h.cashOnHand),
                        sum(h.netCashFlow),
                        sum(h.dailyProfit))
             from HistoricalSecurityHoldingValue h where
                        h.accountId is null and
                        h.userId = :userId and
                        h.date = (select max(h2.date) from HistoricalSecurityHoldingValue h2 where h2.userId = :userId)
             group by h.date
            """)
    Optional<AggregatedHistoricalSecurityHoldingValueDto> aggregateLatest(long userId);
}
