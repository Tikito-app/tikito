package org.tikito.dto.money;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
public class HistoricalBudgetValueDto {
    private Long id;
    private long userId;
    private long budgetId;
    private long groupId;
    private LocalDate date;
    private double budgeted;
    private double spent;
}
