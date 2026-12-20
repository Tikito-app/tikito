import {Injectable} from "@angular/core";
import {catchError, map, Observable, of, switchMap} from "rxjs";
import {SecurityApi} from "../api/security-api";
import {SecurityPerformanceReference} from "../dto/security/security-performance-reference";
import SecurityPrice from "../dto/security/security-price";
import {CacheService} from "./cache-service";

export interface ReferenceData {
  reference: SecurityPerformanceReference;
  prices: SecurityPrice[];
  // null when the prices are in euro
  exchangeRates: SecurityPrice[] | null;
}

@Injectable({
  providedIn: 'root'
})
export class PerformanceReferenceService {

  constructor(private api: SecurityApi) {
  }

  /**
   * The performance references with the prices needed to compare them. It is empty when they cannot be loaded, so the
   * graphs can still be shown.
   */
  getReferenceData(): Observable<ReferenceData[]> {
    return this.api.getSecurityPerformanceReferences().pipe(
      switchMap(references => {
        // without a currency we don't know how to compare the prices
        let usable = references.filter(reference => CacheService.getCurrencyById(reference.currencyId) != null);
        if (usable.length == 0) {
          return of([]);
        }
        let isEuro = (currencyId: number) => CacheService.getCurrencyById(currencyId).currentIsin == 'EUR';
        let ids = new Set<number>();
        usable.forEach(reference => {
          ids.add(reference.securityId);
          if (!isEuro(reference.currencyId)) {
            ids.add(reference.currencyId);
          }
        });
        return this.api.getSecurityPrices([...ids]).pipe(map(prices => usable.map(reference => ({
          reference: reference,
          prices: prices.filter(price => price.securityId == reference.securityId),
          exchangeRates: isEuro(reference.currencyId) ? null : prices.filter(price => price.securityId == reference.currencyId)
        }))));
      }),
      catchError(() => of([]))
    );
  }
}
