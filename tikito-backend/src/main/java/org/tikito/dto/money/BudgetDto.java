package org.tikito.dto.money;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.tikito.dto.DateRange;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
public class BudgetDto {
    private long id;
    private long userId;
    private long groupId;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private DateRange dateRange;
    private int dateRangeAmount; // -1 for infinite
    private double budgeted;
}
