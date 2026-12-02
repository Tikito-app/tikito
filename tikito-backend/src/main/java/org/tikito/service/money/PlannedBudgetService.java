package org.tikito.service.money;

import org.springframework.stereotype.Service;
import org.tikito.dto.money.BudgetDto;
import org.tikito.dto.money.HistoricalBudgetValueDto;
import org.tikito.dto.money.PlannedBudgetValueDto;
import org.tikito.dto.money.PlannedBudgetValueKind;
import org.tikito.dto.money.PlannedBudgetValuePartDto;
import org.tikito.entity.loan.Loan;
import org.tikito.entity.loan.LoanValue;
import org.tikito.entity.money.MoneyTransactionGroup;
import org.tikito.repository.LoanRepository;
import org.tikito.repository.LoanValueRepository;
import org.tikito.service.TimeService;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Everything that is planned to be paid: the values of the budgets, and the payments that are still to be done for the
 * loans. These are kept in separate places (budget values are generated per budget, loan values by the loan
 * calculation), so they are merged when they are read instead of being copied into each other.
 */
@Service
public class PlannedBudgetService {
    /** Without an end date, budgets are generated for two years ahead. Loans, which can run for 30 years, follow that. */
    private static final int DEFAULT_YEARS_AHEAD = 2;

    private final BudgetService budgetService;
    private final LoanRepository loanRepository;
    private final LoanValueRepository loanValueRepository;
    private final TimeService timeService;

    public PlannedBudgetService(final BudgetService budgetService,
                                final LoanRepository loanRepository,
                                final LoanValueRepository loanValueRepository,
                                final TimeService timeService) {
        this.budgetService = budgetService;
        this.loanRepository = loanRepository;
        this.loanValueRepository = loanValueRepository;
        this.timeService = timeService;
    }

    /**
     * @param startDate inclusive, or null for no start
     * @param endDate   exclusive, or null for no end. Loan payments are then limited to two years ahead.
     */
    public List<PlannedBudgetValueDto> getPlannedValues(final long userId, final LocalDate startDate, final LocalDate endDate) {
        final List<PlannedBudgetValueDto> values = new ArrayList<>(getBudgetValues(userId, startDate, endDate));
        values.addAll(getLoanValues(userId, startDate, endDate));
        values.sort(Comparator
                .comparing(PlannedBudgetValueDto::getDate)
                .thenComparing(PlannedBudgetValueDto::getName, String.CASE_INSENSITIVE_ORDER));
        return values;
    }

    private List<PlannedBudgetValueDto> getBudgetValues(final long userId, final LocalDate startDate, final LocalDate endDate) {
        final Map<Long, String> budgetNames = budgetService
                .getBudgets(userId)
                .stream()
                .collect(Collectors.toMap(BudgetDto::getId, BudgetDto::getName));

        return budgetService
                .getHistoricalBudgets(userId, startDate, endDate)
                .stream()
                .map(value -> toDto(value, budgetNames))
                .toList();
    }

    private PlannedBudgetValueDto toDto(final HistoricalBudgetValueDto value, final Map<Long, String> budgetNames) {
        return new PlannedBudgetValueDto(
                PlannedBudgetValueKind.BUDGET,
                value.getBudgetId(),
                budgetNames.getOrDefault(value.getBudgetId(), "Budget " + value.getBudgetId()),
                Set.of(value.getGroupId()),
                value.getDate(),
                value.getBudgeted(),
                value.getSpent(),
                List.of());
    }

    /**
     * Only the simulated loan values, so the payments that are still to be done. The payments of the past are
     * money transactions already and are not planned anymore. If the loan is behind, the missed payments are still
     * planned, they are part of the first simulated period.
     */
    private List<PlannedBudgetValueDto> getLoanValues(final long userId, final LocalDate startDate, final LocalDate endDate) {
        final LocalDate endDateExclusive = endDate != null ? endDate : timeService.now().plusYears(DEFAULT_YEARS_AHEAD);
        final List<PlannedBudgetValueDto> result = new ArrayList<>();

        for (final Loan loan : loanRepository.findByUserId(userId)) {
            if (loan.getLoanParts().isEmpty()) {
                continue;
            }
            final Map<Long, String> partNames = new HashMap<>();
            loan.getLoanParts().forEach(part -> partNames.put(part.getId(), part.getName() == null ? "" : part.getName()));
            final Set<Long> groupIds = loan
                    .getGroups()
                    .stream()
                    .map(MoneyTransactionGroup::getId)
                    .collect(Collectors.toSet());

            final Map<LocalDate, List<LoanValue>> valuesPerDate = loanValueRepository
                    .findSimulatedBetween(partNames.keySet(), startDate, endDateExclusive)
                    .stream()
                    .collect(Collectors.groupingBy(LoanValue::getDate));

            valuesPerDate.forEach((date, values) -> {
                final List<PlannedBudgetValuePartDto> parts = values
                        .stream()
                        .map(value -> new PlannedBudgetValuePartDto(partNames.get(value.getLoanPartId()), value.getLoanPaidThisPeriod() + value.getInterestPaidThisPeriod()))
                        .filter(part -> part.getAmount() != 0)
                        .sorted(Comparator.comparing(PlannedBudgetValuePartDto::getName))
                        .toList();
                final double total = parts.stream().mapToDouble(PlannedBudgetValuePartDto::getAmount).sum();

                if (!parts.isEmpty()) {
                    result.add(new PlannedBudgetValueDto(PlannedBudgetValueKind.LOAN, loan.getId(), loan.getName() == null ? "" : loan.getName(), groupIds, date, total, 0, parts));
                }
            });
        }
        return result;
    }
}
