package org.tikito.controller.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SecurityPerformanceReferenceRequest {
    @NotBlank
    private String name;
    @NotBlank
    private String isin;
    // optional: when empty the symbol is looked up while enriching
    private String symbol;
}
