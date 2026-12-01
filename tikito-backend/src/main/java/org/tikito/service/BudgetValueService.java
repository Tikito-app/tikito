package org.tikito.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.tikito.dto.DateRange;
import org.tikito.dto.money.BudgetDto;
import org.tikito.entity.money.HistoricalBudgetValue;
import org.tikito.entity.money.MoneyTransaction;
import org.tikito.repository.HistoricalBudgetValueRepository;
import org.tikito.repository.MoneyTransactionRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
@Slf4j
public class BudgetValueService {
    private final HistoricalBudgetValueRepository historicalBudgetValueRepository;
    private final MoneyTransactionRepository moneyTransactionRepository;
    private final TimeService timeService;

    public BudgetValueService(final HistoricalBudgetValueRepository historicalBudgetValueRepository,
                              final MoneyTransactionRepository moneyTransactionRepository,
                              final TimeService timeService) {
        this.historicalBudgetValueRepository = historicalBudgetValueRepository;
        this.moneyTransactionRepository = moneyTransactionRepository;
        this.timeService = timeService;
    }

    /**
     * Generates one value per period, where every period is anchored on the budget's start date: a yearly budget
     * starting on 2026-12-02 gets values on 2026-12-02, 2027-12-02, ...; a monthly one on the 2nd of every month and a
     * weekly one on the same weekday every week. The spent amount of a value is the sum of the group's transactions
     * from that value's date up to (not including) the next one. A ONCE or ALL budget gets a single value.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void generateValues(final long userId, final BudgetDto budget) {
        log.info("Recalculating historical budget for {}", budget.getId());

        final List<MoneyTransaction> groupTransactions = moneyTransactionRepository.findByGroupId(budget.getGroupId());
        final LocalDate startDate = getStartDate(budget, groupTransactions);
        // the end date is inclusive: a budget ending on 2027-07-31 has its last value in July 2027 at the latest
        final LocalDate endDate = budget.getEndDate() == null ? timeService.now().plusYears(2) : budget.getEndDate();
        final List<HistoricalBudgetValue> values = new ArrayList<>();

        for (int period = 0; ; period++) {
            final LocalDate periodStart = getPeriodStart(startDate, budget.getDateRange(), period);
            if (periodStart.isAfter(endDate)) {
                break;
            }
            // the last period of a budget with an end date stops at that end date
            final LocalDate nextPeriodStart = getPeriodStart(startDate, budget.getDateRange(), period + 1);
            final LocalDate periodEndExclusive = budget.getEndDate() != null && nextPeriodStart.isAfter(endDate) ? endDate.plusDays(1) : nextPeriodStart;

            final HistoricalBudgetValue value = new HistoricalBudgetValue(userId, budget, periodStart);
            groupTransactions
                    .stream()
                    .filter(transaction -> isWithin(transaction, periodStart, periodEndExclusive))
                    .forEach(transaction -> apply(value, transaction));
            values.add(value);

            if (isSinglePeriod(budget.getDateRange())) {
                break;
            }
        }

        log.info("Persisting {} budget values", values.size());

        historicalBudgetValueRepository.deleteByUserIdAndBudgetId(userId, budget.getId());
        historicalBudgetValueRepository.saveAllAndFlush(values);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteValues(final long userId, final long budgetId) {
        historicalBudgetValueRepository.deleteByUserIdAndBudgetId(userId, budgetId);
    }

    /**
     * The budget's own start date, or when it has none, the date of the first transaction in its group (or today).
     */
    private LocalDate getStartDate(final BudgetDto budget, final List<MoneyTransaction> groupTransactions) {
        if (budget.getStartDate() != null) {
            return budget.getStartDate();
        }
        return groupTransactions
                .stream()
                .map(transaction -> LocalDate.ofInstant(transaction.getTimestamp(), ZoneId.systemDefault()))
                .min(Comparator.naturalOrder())
                .orElse(timeService.now());
    }

    private void apply(final HistoricalBudgetValue value, final MoneyTransaction transaction) {
        value.setSpent(value.getSpent() + transaction.getNormalizedAmount());
    }

    /**
     * The start of the given period, always computed from the start date itself so a monthly budget starting on the
     * 31st stays on the 31st (or the last day of a shorter month) instead of drifting to the 28th.
     */
    static LocalDate getPeriodStart(final LocalDate startDate, final DateRange dateRange, final int period) {
        return switch (dateRange) {
            case YEAR -> startDate.plusYears(period);
            case MONTH -> startDate.plusMonths(period);
            case WEEK -> startDate.plusWeeks(period);
            case DAY -> startDate.plusDays(period);
            // a single period without an end of its own
            case ONCE, ALL -> period == 0 ? startDate : LocalDate.MAX;
        };
    }

    private static boolean isSinglePeriod(final DateRange dateRange) {
        return dateRange == DateRange.ONCE || dateRange == DateRange.ALL;
    }

    private static boolean isWithin(final MoneyTransaction transaction, final LocalDate fromInclusive, final LocalDate toExclusive) {
        final LocalDate date = LocalDate.ofInstant(transaction.getTimestamp(), ZoneId.systemDefault());
        return !date.isBefore(fromInclusive) && date.isBefore(toExclusive);
    }
}
