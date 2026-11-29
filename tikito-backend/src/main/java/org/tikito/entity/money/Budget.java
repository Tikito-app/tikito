package org.tikito.entity.money;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.tikito.dto.DateRange;
import org.tikito.dto.money.BudgetDto;

import java.time.LocalDate;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Budget {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private long userId;
    private long groupId;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    @Enumerated(EnumType.STRING)
    private DateRange dateRange;
    private int dateRangeAmount; // -1 for infinite
    private double budgeted;

    public Budget(final long userId) {
        this.userId = userId;
    }

    public BudgetDto toDto() {
        return new BudgetDto(
                id,
                userId,
                groupId,
                name,
                startDate,
                endDate,
                dateRange,
                dateRangeAmount,
                budgeted);
    }
}
