package org.tikito.service.security;

import org.junit.jupiter.api.Test;
import org.tikito.builder.SecurityTransactionBuilder;
import org.tikito.dto.security.HistoricalSecurityHoldingValueDto;
import org.tikito.entity.security.SecurityPrice;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.tikito.dto.security.SecurityTransactionType.BUY;
import static org.tikito.dto.security.SecurityTransactionType.SELL;
import static org.tikito.dto.security.SecurityTransactionType.TRANSACTION_COST;

public class SecurityCalculatorTest {

    @Test
    void shouldHaveProperCashValues_when_sellTransactionLessThanOriginalAmount() {
        final HistoricalSecurityHoldingValueDto value = HistoricalSecurityHoldingValueDto.builder().build();

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-2).amount(5).type(BUY).build());
        assertEquals(-10, value.getMaxCashInvested());
        assertEquals(0, value.getCashOnHand());

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(1).amount(3).type(SELL).build());
        assertEquals(-10, value.getMaxCashInvested());
        assertEquals(3, value.getCashOnHand());
    }

    @Test
    void shouldHaveProperCashValues_when_sellTransactionMoreThanOriginalAmount() {
        final HistoricalSecurityHoldingValueDto value = HistoricalSecurityHoldingValueDto.builder().build();

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-2).amount(5).type(BUY).build());
        assertEquals(-10, value.getMaxCashInvested());
        assertEquals(0, value.getCashOnHand());

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(4).amount(3).type(SELL).build());
        assertEquals(-10, value.getMaxCashInvested());
        assertEquals(12, value.getCashOnHand());
    }

    @Test
    void shouldHaveProperCashValues_when_buyTransactionWithCashOnHandAndLessAmountThanCashOnHand() {
        final HistoricalSecurityHoldingValueDto value = HistoricalSecurityHoldingValueDto.builder().amount(10)
                .cashOnHand(10)
                .maxCashInvested(-10).build();

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-2).amount(3).type(BUY).build());
        assertEquals(-10, value.getMaxCashInvested());
        assertEquals(4, value.getCashOnHand());
    }

    @Test
    void shouldHaveProperCashValues_when_buyTransactionWithCashOnHandAndMoreAmountThanCashOnHand() {
        final HistoricalSecurityHoldingValueDto value = HistoricalSecurityHoldingValueDto.builder().amount(10)
                .cashOnHand(10)
                .maxCashInvested(-10).build();

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-5).amount(3).type(BUY).build());
        assertEquals(-15, value.getMaxCashInvested());
        assertEquals(0, value.getCashOnHand());
    }

    @Test
    void shouldSupportFractionalAmounts_andLeaveNoRestAfterSellingEverything() {
        final HistoricalSecurityHoldingValueDto value = HistoricalSecurityHoldingValueDto.builder().build();

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-100).amount(0.1).type(BUY).build());
        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-100).amount(0.2).type(BUY).build());
        assertEquals(0.3, value.getAmount());

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(100).amount(0.3).type(SELL).build());
        assertEquals(0, value.getAmount());
    }

    @Test
    void shouldTrackNetCashFlowPerDay_andNotCarryItToNextDay() {
        final SecurityPrice price = new SecurityPrice();
        price.setPrice(10);
        final HistoricalSecurityHoldingValueDto start = HistoricalSecurityHoldingValueDto.builder().build();

        final HistoricalSecurityHoldingValueDto day1 = SecurityCalculator.calculateHistoricalValue(LocalDate.of(2024, 1, 1), start, price,
                new ArrayList<>(List.of(new SecurityTransactionBuilder().price(-8).amount(10).type(BUY).build())));
        assertEquals(80, day1.getNetCashFlow());
        // the position is worth 100 and cost 80
        assertEquals(20, day1.getDailyProfit());

        final HistoricalSecurityHoldingValueDto day2 = SecurityCalculator.calculateHistoricalValue(LocalDate.of(2024, 1, 2), day1, price, null);
        assertEquals(0, day2.getNetCashFlow());
        assertEquals(0, day2.getDailyProfit());

        final SecurityPrice higherPrice = new SecurityPrice();
        higherPrice.setPrice(11);
        final HistoricalSecurityHoldingValueDto day3 = SecurityCalculator.calculateHistoricalValue(LocalDate.of(2024, 1, 3), day2, higherPrice,
                new ArrayList<>(List.of(new SecurityTransactionBuilder().price(11).amount(5).type(SELL).build())));
        assertEquals(-55, day3.getNetCashFlow());
        // 10 * (11 - 10) price movement, the sale itself has no effect on the profit
        assertEquals(10, day3.getDailyProfit());
    }

    @Test
    void shouldIncludeTransactionCostsInWorth() {
        final HistoricalSecurityHoldingValueDto value = HistoricalSecurityHoldingValueDto.builder().build();
        value.setPrice(10);

        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-10).amount(1).type(BUY).build());
        SecurityCalculator.applyTransaction(value, new SecurityTransactionBuilder().price(-2).amount(0).type(TRANSACTION_COST).build());
        SecurityCalculator.calculateWorth(value);

        assertEquals(-2, value.getWorth());
    }

    @Test
    void shouldKeepLastPrice_when_priceMissingOrZero() {
        final SecurityPrice price = new SecurityPrice();
        price.setPrice(10);
        final SecurityPrice zeroPrice = new SecurityPrice();
        zeroPrice.setPrice(0);
        final HistoricalSecurityHoldingValueDto day1 = SecurityCalculator.calculateHistoricalValue(LocalDate.of(2024, 1, 1), HistoricalSecurityHoldingValueDto.builder().build(), price,
                new ArrayList<>(List.of(new SecurityTransactionBuilder().price(-10).amount(2).type(BUY).build())));

        assertEquals(10, SecurityCalculator.calculateHistoricalValue(LocalDate.of(2024, 1, 2), day1, null, null).getPrice());
        assertEquals(10, SecurityCalculator.calculateHistoricalValue(LocalDate.of(2024, 1, 2), day1, zeroPrice, null).getPrice());
    }

    @Test
    void shouldUsePricePaid_when_noPriceKnownYet() {
        final HistoricalSecurityHoldingValueDto day1 = SecurityCalculator.calculateHistoricalValue(LocalDate.of(2024, 1, 1), HistoricalSecurityHoldingValueDto.builder().build(), null,
                new ArrayList<>(List.of(new SecurityTransactionBuilder().price(-12).amount(2).type(BUY).build())));

        assertEquals(12, day1.getPrice());
        assertEquals(0, day1.getWorth());
    }
}
