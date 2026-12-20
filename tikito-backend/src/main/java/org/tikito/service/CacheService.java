package org.tikito.service;

import org.springframework.stereotype.Service;
import org.tikito.dto.security.IsinDto;
import org.tikito.dto.security.SecurityDto;
import org.tikito.dto.security.SecurityType;
import org.tikito.entity.security.Security;
import org.tikito.repository.IsinRepository;
import org.tikito.repository.SecurityPriceRepository;
import org.tikito.repository.SecurityRepository;
import org.tikito.repository.UserAccountRepository;
import org.tikito.service.security.IsinHelper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CacheService {
    private final SecurityRepository securityRepository;
    private final IsinRepository isinRepository;
    private final SecurityPriceRepository securityPriceRepository;
    private final UserAccountRepository userAccountRepository;

    private static Map<Long, SecurityDto> securitiesById = new HashMap<>();
    private Map<Long, List<IsinDto>> isinsBySecurityId = new HashMap<>();
    private final Map<Long, NavigableMap<LocalDate, Double>> exchangeRatesToEuro = new HashMap<>();
    private final List<SecurityDto> currencies = new ArrayList<>();
    private Boolean firstEverUser;
    private final Map<Long, Boolean> isCryptoCache = new HashMap<>();

    public CacheService(final SecurityRepository securityRepository,
                        final IsinRepository isinRepository,
                        final SecurityPriceRepository securityPriceRepository,
                        final UserAccountRepository userAccountRepository) {
        this.securityRepository = securityRepository;
        this.isinRepository = isinRepository;
        this.securityPriceRepository = securityPriceRepository;
        this.userAccountRepository = userAccountRepository;

        refreshCurrencies();
        refreshFirstEverUser();
    }

    public void refreshFirstEverUser() {
        firstEverUser = userAccountRepository.count() == 0;
    }

    public void refreshSecurities() {
        CacheService.securitiesById = securityRepository
                .findAll()
                .stream()
                .map(Security::toDto)
                .collect(Collectors.toMap(SecurityDto::getId, Function.identity()));
        isinsBySecurityId = new HashMap<>();
        isinRepository
                .findAll()
                .forEach(isin -> {
                    isinsBySecurityId.putIfAbsent(isin.getSecurityId(), new ArrayList<>());
                    isinsBySecurityId.get(isin.getSecurityId()).add(isin.toDto());
                });
    }

    public void refreshCurrencies() {
        refreshSecurities();
        currencies.clear();
        currencies.addAll(securityRepository
                .findBySecurityTypes(Set.of(SecurityType.CURRENCY, SecurityType.CRYPTO))
                .stream()
                .map(Security::toDto)
                .toList());

        final Set<Long> currencyIds = currencies
                .stream()
                .map(SecurityDto::getId)
                .collect(Collectors.toSet());
        currencyIds.forEach(id -> exchangeRatesToEuro.put(id, new TreeMap<>()));
        securityPriceRepository
                .findAllBySecurityIdIn(currencyIds)
                .stream()
                // Holidays are stored with a rate of 0, which would make everything in that currency worth 0
                .filter(price -> price.getPrice() > 0)
                .forEach(price ->
                        exchangeRatesToEuro.get(price.getSecurityId())
                                .put(price.getDate(), price.getPrice()));

    }

    public Optional<SecurityDto> getCurrency(final String isin, final Instant timestamp) {
        final LocalDate date = timestamp == null ? null : LocalDate.ofInstant(timestamp, ZoneOffset.UTC);
        return currencies
                .stream()
                .filter(currency ->
                        isinsBySecurityId
                                .get(currency.getId())
                                .stream()
                                .anyMatch(isinDto -> isinDto.getIsin().equals(isin) && IsinHelper.isValid(isinDto, date, null)))
                .findFirst();
    }

    public boolean isCrypto(final long currencyId) {
        if(!isCryptoCache.containsKey(currencyId)) {
            final SecurityDto security = getSecurity(currencyId);
            isCryptoCache.put(currencyId, security != null && security.getSecurityType() == SecurityType.CRYPTO);
        }
        return isCryptoCache.get(currencyId);
    }

    // visible for testing
    public static SecurityDto getSecurity(final long securityId) {
        return CacheService.securitiesById.get(securityId);
    }

    // visible for testing
    public static Optional<SecurityDto> getSecurityByIsin(final String isin) {
        return CacheService.securitiesById
                .values()
                .stream()
                .filter(security -> isin.equals(security.getCurrentIsin()))
                .findAny();
    }

    public static Optional<SecurityDto> getSecurityByName(final String name) {
        return CacheService.securitiesById
                .values()
                .stream()
                .filter(security -> name.equals(security.getName()))
                .findAny();
    }

    public double getExchangeRate(final long currencyId, final LocalDate date) {
        final NavigableMap<LocalDate, Double> pricePerDate = exchangeRatesToEuro.get(currencyId);
        if (pricePerDate == null || pricePerDate.isEmpty()) {
            return 1;
        }
        // Exchange rates are not published on weekends and holidays, so we carry the last known rate forward.
        // Dates before the first known rate use the first known rate, to prevent a jump to 1.0.
        final Map.Entry<LocalDate, Double> entry = pricePerDate.floorEntry(date);
        return entry != null ? entry.getValue() : pricePerDate.firstEntry().getValue();
    }

    public boolean isFirstEverUser() {
        return firstEverUser;
    }

    public void firstEverUserRegistered() {
        firstEverUser = false;
    }

    public String getSecurityName(final long securityId) {
        final SecurityDto security = getSecurity(securityId);
        if(security != null) {
            return security.getName();
        }
        return null;
    }
}
