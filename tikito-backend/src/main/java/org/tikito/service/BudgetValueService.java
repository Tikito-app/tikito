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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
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

    @Transactional(propagation = Propagation.MANDATORY)
    public void generateValues(final long userId, final BudgetDto budget) {
        log.info("Recalculating historical budget for {}", budget.getId());

        final Map<String, List<MoneyTransaction>> transactionsPerDateRange = new HashMap<>();
        final List<HistoricalBudgetValue> values = new ArrayList<>();
        final List<MoneyTransaction> groupTransactions = moneyTransactionRepository.findByGroupId(budget.getGroupId());

        groupTransactions.forEach(transaction -> {
            final String dateRangeString = getDateRangeString(LocalDate.ofInstant(transaction.getTimestamp(), ZoneId.systemDefault()), budget.getDateRange());
            transactionsPerDateRange.putIfAbsent(dateRangeString, new ArrayList<>());
            transactionsPerDateRange.get(dateRangeString).add(transaction);
        });

        final LocalDate startDate = getStartDate(budget, groupTransactions);
        final LocalDate endDate = incrementByDateRange(budget.getEndDate() == null ? timeService.now().plusYears(2) : budget.getEndDate(), budget.getDateRange(), 1);

        for (LocalDate currentDate = startDate;
             !currentDate.isAfter(endDate);
             currentDate = incrementByDateRange(currentDate, budget.getDateRange(), 1)) {
            final String dateRangeString = getDateRangeString(currentDate, budget.getDateRange());
            final HistoricalBudgetValue value = new HistoricalBudgetValue(userId, budget, currentDate);

            if (transactionsPerDateRange.containsKey(dateRangeString)) {
                final List<MoneyTransaction> transactions = transactionsPerDateRange.get(dateRangeString);
                transactions.forEach(transaction -> apply(value, transaction));
            }

            values.add(value);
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

    private LocalDate incrementByDateRange(final LocalDate date, final DateRange dateRange, final int amount) {
        return switch (dateRange) {
            case YEAR, ALL -> date.plusYears(amount).withDayOfYear(1);
            case MONTH -> date.plusMonths(amount).withDayOfMonth(1);
            case WEEK -> date.plusWeeks(amount).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case DAY -> date.plusDays(amount);
            case ONCE -> date.minusYears(9999); // once implies to deal with once, todo: check if this works
        };
    }

    private String getDateRangeString(final LocalDate date, final DateRange dateRange) {
        return switch (dateRange) {
            case YEAR -> Integer.toString(date.getYear());
            case MONTH -> date.getMonthValue() + "-" + date.getYear();
            case WEEK -> date.get(WeekFields.of(Locale.getDefault()).weekOfYear()) + "-" + date.getYear();
            case DAY -> date.getDayOfMonth() + "-" + date.getMonthValue() + "-" + date.getYear();
            case ALL, ONCE -> "";
        };
    }
}
