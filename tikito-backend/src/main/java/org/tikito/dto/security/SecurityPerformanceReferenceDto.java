package org.tikito.dto.security;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SecurityPerformanceReferenceDto {
    private Long id;
    private Long securityId;
    private String name;
    private String isin;
    private String symbol;
    private Long currencyId;
    private LocalDate lastPriceDate;
}
