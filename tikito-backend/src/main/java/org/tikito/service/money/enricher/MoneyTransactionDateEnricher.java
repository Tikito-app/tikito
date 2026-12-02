package org.tikito.service.money.enricher;

import org.tikito.dto.money.MoneyTransactionImportLine;
import org.tikito.service.extractor.DateExtractor;

import java.time.Instant;
import java.util.Optional;

public class MoneyTransactionDateEnricher implements MoneyTransactionEnricher {
    @Override
    public void enrich(final MoneyTransactionImportLine line) {
        // a date from the file itself is leading; the description is only a fallback
        if (line.getTimestamp() != null) {
            return;
        }

        final Optional<Instant> instant = DateExtractor.extractDate(line.getDescription());

        instant.ifPresent(line::setTimestamp);
    }
}
