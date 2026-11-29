package org.tikito.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.tikito.auth.AuthUser;
import org.tikito.controller.request.CreateOrUpdateBudgetRequest;
import org.tikito.dto.money.BudgetDto;
import org.tikito.service.money.BudgetService;

import java.util.List;

@RestController
@RequestMapping("/api/money/budget")
@Transactional
public class BudgetController {
    private final BudgetService budgetService;

    public BudgetController(final BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<List<BudgetDto>> getBudgets(final AuthUser authUser) {
        return ResponseEntity.ok(budgetService.getBudgets(authUser.getId()));
    }

    @GetMapping("/{budgetId}")
    public ResponseEntity<BudgetDto> getBudget(final AuthUser authUser, @PathVariable("budgetId") final long budgetId) {
        return ResponseEntity.ok(budgetService.getBudget(authUser.getId(), budgetId));
    }

    @PostMapping
    public ResponseEntity<BudgetDto> createOrUpdate(final AuthUser authUser, @Valid @RequestBody final CreateOrUpdateBudgetRequest request) {
        return ResponseEntity.ok(budgetService.createOrUpdateBudget(authUser.getId(), request));
    }

    @DeleteMapping("/{budgetId}")
    public ResponseEntity<Void> deleteBudget(final AuthUser authUser, @PathVariable("budgetId") final long budgetId) {
        budgetService.deleteBudget(authUser.getId(), budgetId);
        return ResponseEntity.ok().build();
    }
}
