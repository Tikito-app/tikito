package org.tikito.service.money;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.tikito.controller.request.CreateOrUpdateBudgetRequest;
import org.tikito.dto.money.BudgetDto;
import org.tikito.dto.money.HistoricalBudgetValueDto;
import org.tikito.entity.money.Budget;
import org.tikito.entity.money.HistoricalBudgetValue;
import org.tikito.repository.BudgetRepository;
import org.tikito.repository.HistoricalBudgetValueRepository;
import org.tikito.repository.MoneyTransactionGroupRepository;
import org.tikito.service.BudgetValueService;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
public class BudgetService {
    private final BudgetRepository budgetRepository;
    private final MoneyTransactionGroupRepository moneyTransactionGroupRepository;
    private final HistoricalBudgetValueRepository historicalBudgetValueRepository;
    private final BudgetValueService budgetValueService;

    public BudgetService(final BudgetRepository budgetRepository,
                         final MoneyTransactionGroupRepository moneyTransactionGroupRepository,
                         final HistoricalBudgetValueRepository historicalBudgetValueRepository,
                         final BudgetValueService budgetValueService) {
        this.budgetRepository = budgetRepository;
        this.moneyTransactionGroupRepository = moneyTransactionGroupRepository;
        this.historicalBudgetValueRepository = historicalBudgetValueRepository;
        this.budgetValueService = budgetValueService;
    }

    public List<BudgetDto> getBudgets(final long userId) {
        return budgetRepository
                .findByUserId(userId)
                .stream()
                .map(Budget::toDto)
                .sorted(Comparator.comparing(BudgetDto::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public BudgetDto getBudget(final long userId, final long budgetId) {
        return budgetRepository
                .findByUserIdAndId(userId, budgetId)
                .orElseThrow()
                .toDto();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public BudgetDto createOrUpdateBudget(final long userId, final @Valid @NotNull CreateOrUpdateBudgetRequest request) {
        // the group must exist and belong to this user
        moneyTransactionGroupRepository.findByUserIdAndId(userId, request.getGroupId()).orElseThrow();

        final Budget budget = request.isNew() ? new Budget(userId) : budgetRepository.findByUserIdAndId(userId, request.getId()).orElseThrow();
        budget.setName(request.getName());
        budget.setGroupId(request.getGroupId());
        budget.setStartDate(request.getStartDate());
        budget.setEndDate(request.getEndDate());
        budget.setDateRange(request.getDateRange());
        budget.setDateRangeAmount(request.getDateRangeAmount());
        budget.setBudgeted(request.getBudgeted());
        final BudgetDto dto = budgetRepository.saveAndFlush(budget).toDto();
        budgetValueService.generateValues(userId, dto);
        return dto;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteBudget(final long userId, final long budgetId) {
        budgetValueService.deleteValues(userId, budgetId);
        budgetRepository.deleteByUserIdAndId(userId, budgetId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteBudgetsForGroup(final long userId, final long groupId) {
        historicalBudgetValueRepository.deleteByUserIdAndGroupId(userId, groupId);
        budgetRepository.deleteByUserIdAndGroupId(userId, groupId);
    }

    public List<HistoricalBudgetValueDto> getHistoricalBudgets(final long userId, final LocalDate startDate, final LocalDate endDate) {
        return historicalBudgetValueRepository
                .findByUserIdDateBetween(userId, startDate, endDate)
                .stream()
                .map(HistoricalBudgetValue::toDto)
                .toList();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recalculateHistoricalBudget(final long userId) {
        budgetRepository
                .findByUserId(userId)
                .stream()
                .map(Budget::toDto)
                .forEach(budget -> budgetValueService.generateValues(userId, budget));
    }
}
