package org.tikito.dto.security;

import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class HistoricalSecurityHoldingValueDto {
    private Long id;
    private long userId;
    private Long accountId;
    private Long securityHoldingId;
    private Long securityId;
    private LocalDate date;
    private long currencyId;
    private double exchangeRate;
    private double amount = 0;
    private double price = 0;
    private double totalDividend = 0;
    private double totalAdministrativeCosts = 0;
    private double totalTaxes = 0;
    private double totalTransactionCosts = 0;
    private double totalCashInvested = 0;
    private double totalCashWithdrawn = 0;
    private double worth = 0;
    private double maxCashInvested = 0;
    private double cashOnHand = 0;
    /**
     * Money that flowed into (positive) or out of (negative) the position on this specific day by buying or selling.
     * It is not cumulative, which is what makes it possible to calculate a return for any period.
     */
    private double netCashFlow = 0;
    /**
     * The change of the worth on this specific day (price movement, dividend, taxes and costs), without the effect of
     * money flowing in or out of the position.
     */
    private double dailyProfit = 0;

    public HistoricalSecurityHoldingValueDto(final LocalDate date, final HistoricalSecurityHoldingValueDto previousValue) {
        this.date = date;
        this.userId = previousValue.getUserId();
        this.accountId = previousValue.getAccountId();
        this.securityHoldingId = previousValue.getSecurityHoldingId();
        this.securityId = previousValue.getSecurityId();
        this.currencyId = previousValue.getCurrencyId();
        this.exchangeRate = previousValue.getExchangeRate();
        this.amount = previousValue.getAmount();
        this.price = previousValue.getPrice();
        this.totalDividend = previousValue.getTotalDividend();
        this.totalAdministrativeCosts = previousValue.getTotalAdministrativeCosts();
        this.totalTaxes = previousValue.getTotalTaxes();
        this.totalTransactionCosts = previousValue.getTotalTransactionCosts();
        this.totalCashInvested = previousValue.getTotalCashInvested();
        this.totalCashWithdrawn = previousValue.getTotalCashWithdrawn();
        this.worth = previousValue.getWorth();
        this.maxCashInvested = previousValue.getMaxCashInvested();
        this.cashOnHand = previousValue.getCashOnHand();
    }

    public HistoricalSecurityHoldingValueDto(final Long accountId, final Long securityId, final Long securityHoldingId, final long currencyId) {
        this.accountId = accountId;
        this.securityId = securityId;
        this.securityHoldingId = securityHoldingId;
        this.currencyId = currencyId;
    }
}
