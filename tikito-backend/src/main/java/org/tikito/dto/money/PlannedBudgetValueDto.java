package org.tikito.dto.money;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * One planned amount on one date: either a value of a budget, or the payment that is still planned for a loan.
 * Loan payments are positive amounts, like the expense budgets they are shown with.
 */
@Getter
@AllArgsConstructor
public class PlannedBudgetValueDto {
    private PlannedBudgetValueKind kind;
    /** The id of the budget or of the loan, depending on the kind. */
    private long sourceId;
    /** The name of the budget or of the loan. */
    private String name;
    /** For a budget the group it belongs to; for a loan the groups that are linked to it. */
    private Set<Long> groupIds;
    private LocalDate date;
    /** For a budget the budgeted amount; for a loan the repayment plus interest that is still planned. */
    private double budgeted;
    /** The amount spent so far. Always 0 for a loan, its actual payments are money transactions. */
    private double spent;
    /** For a loan the planned amount per loan part; empty for a budget. */
    private List<PlannedBudgetValuePartDto> parts;
}
