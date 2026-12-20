package org.tikito.service.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.tikito.dto.security.AggregatedHistoricalSecurityHoldingValueDto;
import org.tikito.dto.security.SecurityHoldingFilter;
import org.tikito.repository.*;
import org.tikito.service.BaseTest;
import org.tikito.service.CacheService;
import org.tikito.service.TimeService;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SecurityHoldingServiceTest extends BaseTest {

    @Mock
    private SecurityHoldingRepository securityHoldingRepository;

    @Mock
    private HistoricalSecurityHoldingValueRepository historicalSecurityHoldingValueRepository;

    @Mock
    private SecurityRepository securityRepository;

    @Mock
    private SecurityPriceRepository securityPriceRepository;

    @Mock
    private SecurityTransactionRepository securityTransactionRepository;

    @Mock
    private CacheService cacheService;

    @BeforeEach
    void setup() {
        loginWithUser(1);
    }

    @Test
    void getAggregatedHistoricalHoldingValues_usesFilter() {
        final SecurityHoldingService service = new SecurityHoldingService(securityHoldingRepository,
                historicalSecurityHoldingValueRepository,
                securityRepository,
                securityPriceRepository,
                securityTransactionRepository,
                cacheService,
                new TimeService());
        final SecurityHoldingFilter filter = new SecurityHoldingFilter();
        filter.setAccountIds(Set.of(3L));
        filter.setSecurityIds(Set.of(4L, 5L));
        filter.setStartDate(LocalDate.of(2024, 1, 1));
        final List<AggregatedHistoricalSecurityHoldingValueDto> expected = List.of(new AggregatedHistoricalSecurityHoldingValueDto());
        when(historicalSecurityHoldingValueRepository.aggregateBySecurityAndAccount(1, Set.of(3L), Set.of(4L, 5L), LocalDate.of(2024, 1, 1))).thenReturn(expected);

        assertEquals(expected, service.getAggregatedHistoricalHoldingValues(1, filter));
    }
}
