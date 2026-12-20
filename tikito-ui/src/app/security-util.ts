import {SecurityHoldingValue} from "./dto/security/security-holding-value";
import AggregatedHistoricalHoldingsValue from "./dto/security/aggregated-historical-holdings-value";
import HistoricalHoldingValue from "./dto/security/historical-holding-value";

export class TimeWeightedReturnState {
  cumulative: number = 1;
  previousPositionValue: number | null = null;
}

export class SecurityUtil {
  static getPerformance(holdingValue: SecurityHoldingValue): number {
    let initialCosts = -holdingValue.maxCashInvested;
    let currentValue = this.getPositionValue(holdingValue) + holdingValue.cashOnHand;
    let v = currentValue - initialCosts;
    return v / initialCosts * 100;

  }

  /**
   * Calculates the time weighted return (in percentages) of a position, cumulative from the first value in the list.
   * Because it is calculated from the daily profit and cash flow, the result is the performance of exactly the given
   * period, no matter how much money was put in or taken out in between. The first value is the start (0%).
   *
   * Every day has a return of dailyProfit / (value at the start of the day + money bought that day).
   */
  static getTimeWeightedReturns(values: { positionValue: number, netCashFlow: number, dailyProfit: number }[]): number[] {
    let state = new TimeWeightedReturnState();
    return values.map(value => this.advanceTimeWeightedReturn(state, value));
  }

  /**
   * Adds a single day to the time weighted return and returns the cumulative return in percentages.
   */
  static advanceTimeWeightedReturn(state: TimeWeightedReturnState, value: { positionValue: number, netCashFlow: number, dailyProfit: number }): number {
    if (state.previousPositionValue != null) {
      // Money that is bought today is invested for the price movement of today, so it belongs to the base.
      // Sells are executed first and earn the movement up to the sale, so they don't reduce the base.
      let base = state.previousPositionValue + Math.max(value.netCashFlow, 0);
      if (base > 0) {
        state.cumulative *= 1 + value.dailyProfit / base;
      }
    }
    state.previousPositionValue = value.positionValue;
    return (state.cumulative - 1) * 100;
  }

  /**
   * The return (in percentages) of a performance reference for each of the given dates (yyyy-MM-dd, ascending),
   * cumulative from the first date for which there is a price. Dates before that are null. Days without a price keep
   * the last known one.
   *
   * Prices are converted with the exchange rates to euro. Pass null as exchange rates when the prices are in euro.
   */
  static getReferenceReturns(dates: string[],
                             prices: { date: string, price: number }[],
                             exchangeRates: { date: string, price: number }[] | null): (number | null)[] {
    let priceAt = this.lastKnownPrice(prices);
    let rateAt = exchangeRates == null ? () => 1 : this.lastKnownPrice(exchangeRates);
    let startValue: number | null = null;

    return dates.map(date => {
      let price = priceAt(date);
      let rate = rateAt(date);
      if (price == null || rate == null) {
        return null;
      }
      let value = price * rate;
      startValue = startValue ?? value;
      return (value / startValue - 1) * 100;
    });
  }

  /**
   * Returns a lookup of the last price on or before a date. It must be called with ascending dates.
   */
  private static lastKnownPrice(prices: { date: string, price: number }[]): (date: string) => number | null {
    // days without trading are stored with a price of 0
    let sorted = prices.filter(price => price.price > 0).sort((a, b) => a.date.localeCompare(b.date));
    let index = 0;
    let last: number | null = null;

    return date => {
      while (index < sorted.length && sorted[index].date <= date) {
        last = sorted[index++].price;
      }
      return last;
    };
  }

  /**
   * The profit made in the given period, without the effect of money flowing in or out. The first value is the start
   * of the period and therefore does not count.
   */
  static getProfitOfPeriod(values: { dailyProfit: number }[]): number {
    return values.slice(1).reduce((sum, value) => sum + value.dailyProfit, 0);
  }

  static getPerformanceAggregated(holdingValue: AggregatedHistoricalHoldingsValue): number {
    let initialCosts = -holdingValue.maxCashInvested;
    let currentValue = holdingValue.positionValue + holdingValue.cashOnHand;
    let v = currentValue - initialCosts;
    return v / initialCosts * 100;
  }

  /**
   * Returns the total value of this holding of it would be sold now
   * @param holdingValue
   */
  static getTotalValue(holdingValue: SecurityHoldingValue): number {
    return this.getTotalProfit(holdingValue) + this.getTotalCosts(holdingValue);
  }

  /**
   * Returns the total profit of this holding if it would be sold now
   * @param holdingValue
   */
  static getTotalProfit(holdingValue: SecurityHoldingValue): number {
    return this.getPositionValue(holdingValue)
      + holdingValue.totalCashWithdrawn
      + holdingValue.totalDividend
  }

  static getTotalProfitAggregated(holdingValue: AggregatedHistoricalHoldingsValue): number {
    return holdingValue.positionValue
      // + holdingValue.totalCashWithdrawn
      + holdingValue.totalDividend

  }

  /**
   * Returns the costs of this holding if it would be withdrawn now
   * @param holdingValue
   */
  static getTotalCosts(holdingValue: SecurityHoldingValue): number {
    return holdingValue.totalCashInvested
      + holdingValue.totalTaxes
      + holdingValue.totalTransactionCosts;
  }

  /**
   * The value of the current position (without any dividend, taxes etc.)
   */
  static getPositionValue(holdingValue: SecurityHoldingValue): number {
    return holdingValue.price * holdingValue.amount;
  }

  static aggregateHistoricalHoldingValue(v1: HistoricalHoldingValue, v2: HistoricalHoldingValue) {
    if (v1 == null) {
      return Object.assign(new HistoricalHoldingValue(), v2);
    }
    v1.netCashFlow += v2.netCashFlow;
    v1.dailyProfit += v2.dailyProfit;
    v1.amount += v2.amount;
    v1.maxCashInvested += v2.maxCashInvested;
    v1.cashOnHand += v2.cashOnHand;
    v1.totalAdministrativeCosts += v2.totalAdministrativeCosts;
    v1.totalCashWithdrawn += v2.totalCashWithdrawn;
    v1.totalCashInvested += v2.totalCashInvested;
    v1.totalDividend += v2.totalDividend;
    v1.totalTaxes += v2.totalTaxes;
    v1.worth += v2.worth;
    return v1;
  }
}
