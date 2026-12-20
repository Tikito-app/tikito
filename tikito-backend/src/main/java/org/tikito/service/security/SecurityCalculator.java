package org.tikito.service.security;

import org.tikito.dto.security.HistoricalSecurityHoldingValueDto;
import org.tikito.dto.security.SecurityTransactionType;
import org.tikito.entity.security.SecurityPrice;
import org.tikito.entity.security.SecurityTransaction;

import java.time.LocalDate;
import java.util.List;

public final class SecurityCalculator {
    private static final double AMOUNT_PRECISION = 1e8;

    private SecurityCalculator() {

    }

    /**
     * Calculates the holding value on a specific timestamp, based on the previous value of the holding, current company
     * price and a list of transactions that might be executed that day. It will first process the list of transactions,
     * and then it will calculate the value of the holding. Therefore, the value of the holding is the value of the
     * holding at the end of the day of the timestamp.
     */
    public static HistoricalSecurityHoldingValueDto calculateHistoricalValue(final LocalDate currentTimestamp,
                                                                             final HistoricalSecurityHoldingValueDto previousHoldingValue,
                                                                             final SecurityPrice securityPrice,
                                                                             final List<SecurityTransaction> transactions) {
        final HistoricalSecurityHoldingValueDto newHoldingValue = new HistoricalSecurityHoldingValueDto(currentTimestamp, previousHoldingValue);
        // A missing price (or a price of 0) keeps the last known price, otherwise the value of the position drops to 0
        if (securityPrice != null && securityPrice.getPrice() != 0) {
            newHoldingValue.setPrice(securityPrice.getPrice());
        }

        if (transactions != null) {
            // because we could sell/buy at the same date, we order the transactions here to
            // that we first sell and then the rest. Even if we would first buy and then sell, in terms of aggregation,
            // the money would still flow as if it was sell first and then buy
            sortTransactions(transactions);
            transactions.forEach(transaction -> applyTransaction(newHoldingValue, transaction));

            // There is no price known yet (for example, bought before the first known price), so we use the price paid
            if (newHoldingValue.getPrice() == 0) {
                transactions.stream()
                        .filter(transaction -> transaction.getAmount() != 0 && transaction.getPrice() != 0 && isTrade(transaction.getTransactionType()))
                        .findFirst()
                        .ifPresent(transaction -> newHoldingValue.setPrice(Math.abs(transaction.getPrice())));
            }
        }
        calculateWorth(newHoldingValue);
        // The worth is cumulative, so the difference is the profit of this day. Cash that flows in or out of the
        // position by buying or selling doesn't change the worth, so it is not part of the profit.
        newHoldingValue.setDailyProfit(newHoldingValue.getWorth() - previousHoldingValue.getWorth());

        return newHoldingValue;
    }

    /**
     * Applies a single transaction to the current value of the holding.
     */
    public static void applyTransaction(final HistoricalSecurityHoldingValueDto newHoldingValue, final SecurityTransaction transaction) {
        final double costs = transaction.getAmount() * transaction.getPrice();
        double totalMutation = 0;

        switch (transaction.getTransactionType()) {
            case BUY:
                newHoldingValue.setTotalCashInvested(newHoldingValue.getTotalCashInvested() + costs);
                // buying has a negative price, so the position receives -costs
                newHoldingValue.setNetCashFlow(newHoldingValue.getNetCashFlow() - costs);
                totalMutation = costs;
            case BUY_PRODUCT_CHANGE:
            case BUY_ISIN_CHANGE:
                newHoldingValue.setAmount(roundAmount(newHoldingValue.getAmount() + transaction.getAmount()));
                break;
            case SELL:
                newHoldingValue.setTotalCashWithdrawn(newHoldingValue.getTotalCashWithdrawn() + costs);
                newHoldingValue.setNetCashFlow(newHoldingValue.getNetCashFlow() - costs);
                totalMutation = costs;
            case SELL_PRODUCT_CHANGE:
            case SELL_ISIN_CHANGE:
                newHoldingValue.setAmount(roundAmount(newHoldingValue.getAmount() - transaction.getAmount()));
                break;
            case DIVIDEND:
                newHoldingValue.setTotalDividend(newHoldingValue.getTotalDividend() + transaction.getPrice());
                totalMutation = transaction.getPrice();
                break;
            case COUNTRY_TAX:
            case TAX:
            case DIVIDEND_TAX:
                newHoldingValue.setTotalTaxes(newHoldingValue.getTotalTaxes() + transaction.getPrice());
                totalMutation = transaction.getPrice();
                break;
            case TRANSACTION_COST:
                newHoldingValue.setTotalTransactionCosts(newHoldingValue.getTotalTransactionCosts() + transaction.getPrice());
                totalMutation = transaction.getPrice();
                break;
            case ADMIN_COSTS:
            case AANSLUITKOSTEN:
                newHoldingValue.setTotalAdministrativeCosts(newHoldingValue.getTotalAdministrativeCosts() + transaction.getPrice());
                totalMutation = transaction.getPrice();
                break;
//            case IDEAL_DEPOSIT:
//                newHoldingValue.setMaxCashInvested(newHoldingValue.getMaxCashInvested() + transaction.getPrice());
//                newHoldingValue.setCashOnHand();
        }

        if (totalMutation < 0) {
            if (newHoldingValue.getCashOnHand() > 0) {
                final double maxAmountToSubtract = Math.min(newHoldingValue.getCashOnHand(), -totalMutation);
                newHoldingValue.setCashOnHand(newHoldingValue.getCashOnHand() - maxAmountToSubtract);
                final double remainingAmount = totalMutation + maxAmountToSubtract;
                if (remainingAmount < 0) {
                    newHoldingValue.setMaxCashInvested(newHoldingValue.getMaxCashInvested() + remainingAmount);
                }
            } else {
                newHoldingValue.setMaxCashInvested(newHoldingValue.getMaxCashInvested() + totalMutation);
            }
        } else {
            newHoldingValue.setCashOnHand(newHoldingValue.getCashOnHand() + totalMutation);
        }
    }

    /**
     * Calculate the total worth of a holding. The formula is:
     * total value of the current holding - money put into the account + dividend - external costs
     */
    public static void calculateWorth(final HistoricalSecurityHoldingValueDto holdingValue) {
        final double currentHoldingValue = holdingValue.getAmount() * holdingValue.getPrice();
        holdingValue.setWorth(calculateWorth(currentHoldingValue,
                holdingValue.getTotalCashInvested(),
                holdingValue.getTotalCashWithdrawn(),
                holdingValue.getTotalAdministrativeCosts(),
                holdingValue.getTotalTaxes(),
                holdingValue.getTotalTransactionCosts(),
                holdingValue.getTotalDividend()));
    }

    public static double calculateWorth(final double currentHoldingValue,
                                        final double totalCashInvested,
                                        final double totalCashWithdrawn,
                                        final double totalAdministrativeCosts,
                                        final double totalTaxes,
                                        final double totalTransactionCosts,
                                        final double totalDividend) {
        final double worthIfWithdrawnNow = currentHoldingValue + totalCashInvested + totalCashWithdrawn;
        final double externalCosts = totalAdministrativeCosts + totalTaxes + totalTransactionCosts;

        return worthIfWithdrawnNow
                + totalDividend
                + externalCosts;
    }


    /**
     * Sorts transactions: SELL transactions come first, then sorted by ID.
     *
     * @param transactions The list of transactions to sort.
     */
    private static void sortTransactions(final List<SecurityTransaction> transactions) {
        transactions.sort((t1, t2) -> {
            final boolean isT1Sell = isSell(t1.getTransactionType());
            final boolean isT2Sell = isSell(t2.getTransactionType());

            if (isT1Sell && !isT2Sell) {
                return -1;
            } else if (!isT1Sell && isT2Sell) {
                return 1;
            } else {
                return Long.compare(t1.getId(), t2.getId());
            }
        });
    }

    /**
     * Amounts can be fractional (crypto, fractional shares). Rounding prevents that floating point errors leave a
     * tiny rest behind after the position is sold.
     */
    private static double roundAmount(final double amount) {
        return Math.round(amount * AMOUNT_PRECISION) / AMOUNT_PRECISION;
    }

    private static boolean isTrade(final SecurityTransactionType transactionType) {
        return transactionType == SecurityTransactionType.BUY || transactionType == SecurityTransactionType.SELL;
    }

    private static boolean isSell(final SecurityTransactionType transactionType) {
        return transactionType == SecurityTransactionType.SELL ||
                transactionType == SecurityTransactionType.SELL_ISIN_CHANGE ||
                transactionType == SecurityTransactionType.SELL_PRODUCT_CHANGE;
    }
}
