package org.tikito.service.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;
import org.tikito.config.TestcontainersConfiguration;
import org.tikito.dto.security.AggregatedHistoricalSecurityHoldingValueDto;
import org.tikito.dto.security.SecurityHoldingFilter;
import org.tikito.entity.security.HistoricalSecurityHoldingValue;
import org.tikito.entity.security.SecurityPrice;
import org.tikito.service.BaseIntegrationTest;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
@ContextConfiguration(classes = TestcontainersConfiguration.class)
class AggregatedHistoricalSecurityHoldingValueTest extends BaseIntegrationTest {
    private static final LocalDate DAY_1 = LocalDate.of(2024, 1, 1);
    private static final LocalDate DAY_2 = LocalDate.of(2024, 1, 2);
    private long userId;

    @BeforeEach
    void setUp() {
        userId = withDefaultUserAccount().getId();
        // security 1 is in both accounts, security 2 only in account 20. The holdings without account are the totals.
        save(1L, null, DAY_1, 3, 10, 100, 30);
        save(1L, null, DAY_2, 3, 11, 100, 33);
        save(1L, 10L, DAY_1, 1, 10, 40, 10);
        save(1L, 10L, DAY_2, 1, 11, 40, 11);
        save(1L, 20L, DAY_1, 2, 10, 60, 20);
        save(1L, 20L, DAY_2, 2, 11, 60, 22);
        save(2L, null, DAY_1, 5, 2, 7, 10);
        save(2L, null, DAY_2, 5, 3, 7, 15);
        save(2L, 20L, DAY_1, 5, 2, 7, 10);
        save(2L, 20L, DAY_2, 5, 3, 7, 15);
    }

    @Test
    void shouldSumHoldingsWithoutAccount_when_noAccountFilter() {
        final List<AggregatedHistoricalSecurityHoldingValueDto> result = securityHoldingService.getAggregatedHistoricalHoldingValues(userId, new SecurityHoldingFilter());

        assertEquals(2, result.size());
        assertEquals(DAY_1, result.get(0).getDate());
        assertEquals(40, result.get(0).getPositionValue()); // 3 * 10 + 5 * 2
        assertEquals(107, result.get(0).getTotalCashInvested());
        assertEquals(48, result.get(1).getPositionValue()); // 3 * 11 + 5 * 3
    }

    @Test
    void shouldOnlySumGivenAccounts_when_accountFilter() {
        final SecurityHoldingFilter filter = new SecurityHoldingFilter();
        filter.setAccountIds(Set.of(10L));

        final List<AggregatedHistoricalSecurityHoldingValueDto> result = securityHoldingService.getAggregatedHistoricalHoldingValues(userId, filter);

        assertEquals(2, result.size());
        assertEquals(10, result.get(0).getPositionValue());
        assertEquals(11, result.get(1).getPositionValue());
    }

    @Test
    void shouldOnlySumGivenSecurities_when_securityFilter() {
        final SecurityHoldingFilter filter = new SecurityHoldingFilter();
        filter.setSecurityIds(Set.of(2L));

        final List<AggregatedHistoricalSecurityHoldingValueDto> result = securityHoldingService.getAggregatedHistoricalHoldingValues(userId, filter);

        assertEquals(2, result.size());
        assertEquals(10, result.get(0).getPositionValue());
        assertEquals(15, result.get(1).getPositionValue());
    }

    @Test
    void shouldSkipEarlierDates_when_startDate() {
        final SecurityHoldingFilter filter = new SecurityHoldingFilter();
        filter.setStartDate(DAY_2);

        final List<AggregatedHistoricalSecurityHoldingValueDto> result = securityHoldingService.getAggregatedHistoricalHoldingValues(userId, filter);

        assertEquals(1, result.size());
        assertEquals(DAY_2, result.getFirst().getDate());
    }

    @Test
    void shouldCarryExchangeRateForward_when_rateMissingOnWeekend() {
        final long dollarId = CURRENCY_DOLLAR_ID;
        savePrice(dollarId, LocalDate.of(2024, 1, 5), 0.9); // friday
        savePrice(dollarId, LocalDate.of(2024, 1, 8), 0.8); // monday
        savePrice(dollarId, LocalDate.of(2024, 1, 9), 0); // a holiday is stored with a rate of 0
        cacheService.refreshCurrencies();

        assertEquals(0.9, cacheService.getExchangeRate(dollarId, LocalDate.of(2024, 1, 6))); // saturday
        assertEquals(0.9, cacheService.getExchangeRate(dollarId, LocalDate.of(2024, 1, 7))); // sunday
        assertEquals(0.8, cacheService.getExchangeRate(dollarId, LocalDate.of(2024, 1, 8)));
        assertEquals(0.8, cacheService.getExchangeRate(dollarId, LocalDate.of(2024, 1, 9)));
        assertEquals(0.8, cacheService.getExchangeRate(dollarId, LocalDate.of(2024, 2, 1))); // after the last known rate
        assertEquals(0.9, cacheService.getExchangeRate(dollarId, LocalDate.of(2023, 12, 1))); // before the first known rate
    }

    private void savePrice(final long securityId, final LocalDate date, final double price) {
        final SecurityPrice securityPrice = new SecurityPrice();
        securityPrice.setSecurityId(securityId);
        securityPrice.setDate(date);
        securityPrice.setPrice(price);
        securityPriceRepository.saveAndFlush(securityPrice);
    }

    private void save(final long securityId, final Long accountId, final LocalDate date, final double amount, final double price, final double cashInvested, final double worth) {
        final HistoricalSecurityHoldingValue value = new HistoricalSecurityHoldingValue();
        value.setUserId(userId);
        value.setSecurityId(securityId);
        value.setSecurityHoldingId(1L);
        value.setAccountId(accountId);
        value.setDate(date);
        value.setCurrencyId(CURRENCY_EURO_ID);
        value.setExchangeRate(1);
        value.setAmount(amount);
        value.setPrice(price);
        value.setTotalCashInvested(cashInvested);
        value.setWorth(worth);
        historicalSecurityHoldingValueRepository.saveAndFlush(value);
    }
}
