package org.tikito.service.money.enricher;

import org.junit.jupiter.api.Test;
import org.tikito.dto.money.MoneyTransactionImportLine;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MoneyTransactionDateEnricherTest {
    private static final String DESCRIPTION = "Card sequence no.: 007 09/11/2024 14:47 Transaction: W00225 Term: 24S302 Value date: 10/11/2024";

    private final MoneyTransactionDateEnricher enricher = new MoneyTransactionDateEnricher();

    @Test
    void enrich_given_timestampFromFile_keepsTimestamp() {
        final MoneyTransactionImportLine line = new MoneyTransactionImportLine();
        line.setTimestamp(Instant.parse("2024-11-10T00:00:00Z"));
        line.setDescription(DESCRIPTION);

        enricher.enrich(line);

        assertEquals(Instant.parse("2024-11-10T00:00:00Z"), line.getTimestamp());
    }

    @Test
    void enrich_given_noTimestamp_usesDateFromDescription() {
        final MoneyTransactionImportLine line = new MoneyTransactionImportLine();
        line.setDescription(DESCRIPTION);

        enricher.enrich(line);

        assertEquals(Instant.parse("2024-11-09T14:47:00Z"), line.getTimestamp());
    }
}
