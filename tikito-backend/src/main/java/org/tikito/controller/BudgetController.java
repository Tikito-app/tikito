package org.tikito.controller;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.tikito.auth.AuthUser;
import org.tikito.controller.request.CreateOrUpdateBudgetRequest;
import org.tikito.dto.money.BudgetDto;
import org.tikito.dto.money.PlannedBudgetValueDto;
import org.tikito.service.money.BudgetService;
import org.tikito.service.money.PlannedBudgetService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/money/budget")
@Transactional
public class BudgetController {
    private final BudgetService budgetService;
    private final PlannedBudgetService plannedBudgetService;

    public BudgetController(final BudgetService budgetService,
                            final PlannedBudgetService plannedBudgetService) {
        this.budgetService = budgetService;
        this.plannedBudgetService = plannedBudgetService;
    }

    @GetMapping
    public ResponseEntity<List<BudgetDto>> getBudgets(final AuthUser authUser) {
        return ResponseEntity.ok(budgetService.getBudgets(authUser.getId()));
    }

    /**
     * The budget values and the payments that are still planned for the loans, in one list.
     * The start date is inclusive and the end date exclusive.
     */
    @GetMapping("/planned")
    public ResponseEntity<List<PlannedBudgetValueDto>> getPlannedValues(final AuthUser authUser,
                                                                        @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate startDate,
                                                                        @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate endDate) {
        return ResponseEntity.ok(plannedBudgetService.getPlannedValues(authUser.getId(), startDate, endDate));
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
