package org.tikito.service;

import org.tikito.dto.OverviewDto;
import org.tikito.dto.security.AggregatedHistoricalSecurityHoldingValueDto;
import org.tikito.repository.HistoricalSecurityHoldingValueRepository;
import org.springframework.stereotype.Service;

@Service
public class OverviewService {
    private final HistoricalSecurityHoldingValueRepository historicalSecurityHoldingValueRepository;

    public OverviewService(final HistoricalSecurityHoldingValueRepository historicalSecurityHoldingValueRepository) {
        this.historicalSecurityHoldingValueRepository = historicalSecurityHoldingValueRepository;
    }

    public OverviewDto getOverview(final long userId) {
        final OverviewDto overviewDto = new OverviewDto();

        historicalSecurityHoldingValueRepository
                .aggregateLatest(userId)
                .ifPresent(value -> apply(overviewDto, value));

        return overviewDto;
    }

    private static void apply(final OverviewDto overviewDto, final AggregatedHistoricalSecurityHoldingValueDto value) {
        overviewDto.setPositionValue(value.getPositionValue());
        overviewDto.setTotalDividend(value.getTotalDividend());
        overviewDto.setTotalAdministrativeCosts(value.getTotalAdministrativeCosts());
        overviewDto.setTotalTaxes(value.getTotalTaxes());
        overviewDto.setTotalTransactionCosts(value.getTotalTransactionCosts());
        overviewDto.setTotalCashInvested(value.getTotalCashInvested());
        overviewDto.setTotalCashWithdrawn(value.getTotalCashWithdrawn());
        overviewDto.setWorth(value.getWorth());
        overviewDto.setMaxCashInvested(value.getMaxCashInvested());
        overviewDto.setCashOnHand(value.getCashOnHand());
    }
}
