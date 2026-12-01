package org.tikito.dto.loan;

import lombok.Getter;
import org.tikito.dto.DateRange;
import org.tikito.entity.loan.LoanInterest;
import org.tikito.entity.loan.LoanPart;
import org.tikito.util.Util;

public class MortgageCalculator extends LoanValueCalculator {

    public static double calculateAnnuiteit(final double totalAmount, final double interestPerMonthMultiplier, final long amountOfPeriodsInDateRange) {
        if(interestPerMonthMultiplier == 0) {
            // no interest
            return totalAmount / amountOfPeriodsInDateRange;
        }

        return totalAmount *
                interestPerMonthMultiplier /
                (1 - Math.pow(1 + interestPerMonthMultiplier, -amountOfPeriodsInDateRange));
    }


    /**
     * Returns the payment for one period, split in the scheduled repayment and the interest.
     * <p>
     * The repayment follows the original schedule and does not depend on missed payments: it is the annuiteit minus the
     * interest over the scheduled balance, so all scheduled repayments add up to exactly the loan amount. Repayments
     * that were missed earlier are not part of it; they are already part of the amount that should have been repaid
     * in total (adding them here as well would count them twice and make that total grow exponentially).
     * <p>
     * The interest, on the other hand, is calculated over the actual remaining amount, because the part of the loan
     * that has not been repaid yet still costs interest.
     *
     * @param scheduledRepaymentSoFar the total repayment that should have been done in the periods before this one
     */
    public static RangedPayment calculateMonthlyTotalPaymentAmount(final DateRange dateRange, final LoanPart loanPart, final LoanInterest interest, final double scheduledRepaymentSoFar) {
        return switch (loanPart.getLoanType()) {
            case GENERIC, STUDENT -> null;
            case MORTGAGE_ANNUITEIT -> calculateMonthlyTotalPaymentAmountAnnuity(dateRange, loanPart, interest, scheduledRepaymentSoFar);
            case MORTGAGE_LINEAR -> calculateMonthlyTotalPaymentAmountLinear(dateRange, loanPart, interest);
        };
    }

    public static RangedPayment calculateMonthlyTotalPaymentAmountLinear(final DateRange dateRange, final LoanPart loanPart, final LoanInterest interest) {
        final int dateRangeAmountPerPeriod = getDateRangeAmountPerPeriod(dateRange);
        final long amountOfPeriodsInDateRange = Util.getChronoUnit(dateRange).between(interest.getStartDate(), loanPart.getEndDate());
        final double repayment = loanPart.getAmount() / amountOfPeriodsInDateRange;
        final double interestPerDateRangeMultiplier = interest.getAmount() / 100 / dateRangeAmountPerPeriod;
        final double interestPaid = loanPart.getRemainingAmount() * interestPerDateRangeMultiplier;
        return new RangedPayment(repayment, interestPaid);
    }

    public static RangedPayment calculateMonthlyTotalPaymentAmountAnnuity(final DateRange dateRange, final LoanPart loanPart, final LoanInterest interest, final double scheduledRepaymentSoFar) {
        // todo: what if the interest changes over time. Does the annuiteit also changes?
        // duration is from the start of the interest, until to end of the loan
        final int dateRangeAmountPerPeriod = getDateRangeAmountPerPeriod(dateRange);
        final long amountOfPeriodsInDateRange = Util.getChronoUnit(dateRange).between(interest.getStartDate(), loanPart.getEndDate());
        final double interestPerDateRangeMultiplier = interest.getAmount() / 100 / dateRangeAmountPerPeriod;
        final double annuiteit = calculateAnnuiteit(loanPart.getAmount(), interestPerDateRangeMultiplier, amountOfPeriodsInDateRange);
        final double scheduledInterest = (loanPart.getAmount() - scheduledRepaymentSoFar) * interestPerDateRangeMultiplier;
        final double interestPaid = loanPart.getRemainingAmount() * interestPerDateRangeMultiplier;
        final double repayment = annuiteit - scheduledInterest;
        return new RangedPayment(repayment, interestPaid);
    }

    public static int getDateRangeAmountPerPeriod(final DateRange dateRange) {
        return switch (dateRange) {
            case YEAR -> 1;
            case MONTH -> 12;
            case WEEK -> 52; // todo, not always 52
            case DAY, ALL -> 365; // todo, not always 365
            case ONCE -> -1; // todo
        };
    }

    @Getter
    public static class RangedPayment {
        private double repayment;
        private double interest;
        private double total;

        public RangedPayment(final double repayment, final double interest) {
            this.repayment = repayment;
            this.interest = interest;
            this.total = repayment + interest;
        }

        public void addToInterest(final double amount) {
            this.interest += amount;
            total = repayment + interest;
        }

        public void addToRepayment(final double amount) {
            this.repayment += amount;
            total = repayment + interest;
        }
    }
}
