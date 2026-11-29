package org.tikito.service.money;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.tikito.controller.request.CreateOrUpdateBudgetRequest;
import org.tikito.dto.money.BudgetDto;
import org.tikito.entity.money.Budget;
import org.tikito.repository.BudgetRepository;
import org.tikito.repository.MoneyTransactionGroupRepository;

import java.util.Comparator;
import java.util.List;

@Service
public class BudgetService {
    private final BudgetRepository budgetRepository;
    private final MoneyTransactionGroupRepository moneyTransactionGroupRepository;

    public BudgetService(final BudgetRepository budgetRepository,
                         final MoneyTransactionGroupRepository moneyTransactionGroupRepository) {
        this.budgetRepository = budgetRepository;
        this.moneyTransactionGroupRepository = moneyTransactionGroupRepository;
    }

    public List<BudgetDto> getBudgets(final long userId) {
        return budgetRepository
                .findByUserId(userId)
                .stream()
                .map(Budget::toDto)
                .sorted(Comparator.comparing(BudgetDto::getId))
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
        budget.setGroupId(request.getGroupId());
        budget.setStartDate(request.getStartDate());
        budget.setEndDate(request.getEndDate());
        budget.setDateRange(request.getDateRange());
        budget.setDateRangeAmount(request.getDateRangeAmount());
        budget.setBudgeted(request.getBudgeted());
        return budgetRepository.saveAndFlush(budget).toDto();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteBudget(final long userId, final long budgetId) {
        budgetRepository.deleteByUserIdAndId(userId, budgetId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteBudgetsForGroup(final long userId, final long groupId) {
        budgetRepository.deleteByUserIdAndGroupId(userId, groupId);
    }
}
