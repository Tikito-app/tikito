package org.tikito.controller.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.tikito.dto.DateRange;

import java.time.LocalDate;

@Getter
@Setter
public class CreateOrUpdateBudgetRequest extends CreateOrUpdateRequest {
    @NotNull
    private Long groupId;
    private LocalDate startDate;
    private LocalDate endDate;
    @NotNull
    private DateRange dateRange;
    @NotNull
    private Integer dateRangeAmount;
    @NotNull
    private Double budgeted;
}
