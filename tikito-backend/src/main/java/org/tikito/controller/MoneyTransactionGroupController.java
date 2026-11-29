package org.tikito.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.tikito.auth.AuthUser;
import org.tikito.controller.request.CreateOrUpdateMoneyTransactionGroupRequest;
import org.tikito.dto.money.HistoricalBudgetValueDto;
import org.tikito.dto.money.MoneyTransactionFilter;
import org.tikito.dto.money.MoneyTransactionGroupDto;
import org.tikito.service.money.BudgetService;
import org.tikito.service.money.MoneyTransactionGroupService;

import java.util.List;

@RestController
@RequestMapping("/api/money/transactions-group")
@Transactional
public class MoneyTransactionGroupController {
    private final MoneyTransactionGroupService groupService;
    private final BudgetService budgetService;

    public MoneyTransactionGroupController(final MoneyTransactionGroupService groupService,
                                           final BudgetService budgetService) {
        this.groupService = groupService;
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<List<MoneyTransactionGroupDto>> getGroups(final AuthUser authUser) {
        return ResponseEntity.ok(groupService.getGroups(authUser.getId()));
    }

    @GetMapping("/{groupId}/details")
    public ResponseEntity<MoneyTransactionGroupDto> getGroup(final AuthUser authUser, @PathVariable("groupId") final long groupId) {
        return ResponseEntity.ok(groupService.getGroup(authUser.getId(), groupId));
    }

    @PostMapping
    public ResponseEntity<MoneyTransactionGroupDto> createOrUpdate(final AuthUser authUser, @Valid @RequestBody final CreateOrUpdateMoneyTransactionGroupRequest request) {
        return ResponseEntity.ok(groupService.createOrUpdateGroup(authUser.getId(), request));
    }

    @DeleteMapping("/{groupId}")
    public ResponseEntity<Void> deleteGroup(final AuthUser authUser, @PathVariable("groupId") final long groupId) {
        groupService.deleteGroup(authUser.getId(), groupId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/historical-budget-values")
    public ResponseEntity<List<HistoricalBudgetValueDto>> getHistoricalBudgets(final AuthUser authUser, @Valid final MoneyTransactionFilter filter) {
        return ResponseEntity.ok(budgetService.getHistoricalBudgets(authUser.getId(), filter.getStartDate(), filter.getEndDate()));
    }

    @GetMapping("/recalculate-historical-budget")
    public ResponseEntity<Void> recalculateHistoricalBudget(final AuthUser authUser) {
        budgetService.recalculateHistoricalBudget(authUser.getId());
        return ResponseEntity.ok().build();
    }
}
