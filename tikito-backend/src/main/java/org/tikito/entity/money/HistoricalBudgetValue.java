package org.tikito.entity.money;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.tikito.dto.money.HistoricalBudgetValueDto;
import org.tikito.dto.money.BudgetDto;

import java.time.LocalDate;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class HistoricalBudgetValue {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private long userId;
    private long budgetId;
    private long groupId;
    private LocalDate date;
    private double budgeted;
    private double spent;

    public HistoricalBudgetValue(final long userId, final BudgetDto budget, final LocalDate date) {
        this.userId = userId;
        this.budgetId = budget.getId();
        this.groupId = budget.getGroupId();
        this.date = date;
        this.budgeted = budget.getBudgeted();
    }

    public HistoricalBudgetValueDto toDto() {
        return new HistoricalBudgetValueDto(
                id,
                userId,
                budgetId,
                groupId,
                date,
                budgeted,
                spent);
    }
}
