import {SecurityUtil} from "./security-util";

describe('SecurityUtil time weighted return', () => {
  it('should start at 0 and ignore money flowing in and out', () => {
    let values = [
      {positionValue: 100, netCashFlow: 100, dailyProfit: 0},
      // price goes up 10%
      {positionValue: 110, netCashFlow: 0, dailyProfit: 10},
      // 110 extra is bought, the position doubles but that is not performance
      {positionValue: 220, netCashFlow: 110, dailyProfit: 0},
      // price goes up 10% again
      {positionValue: 242, netCashFlow: 0, dailyProfit: 22},
    ];

    let result = SecurityUtil.getTimeWeightedReturns(values);

    expect(result[0]).toBe(0);
    expect(result[1]).toBeCloseTo(10);
    expect(result[2]).toBeCloseTo(10);
    expect(result[3]).toBeCloseTo(21);
  });

  it('should not show a spike when a small position is increased a lot the next day', () => {
    let result = SecurityUtil.getTimeWeightedReturns([
      {positionValue: 12, netCashFlow: 12, dailyProfit: 0},
      // 138 is bought, the whole 150 loses 14
      {positionValue: 135, netCashFlow: 138, dailyProfit: -14},
    ]);

    expect(result[1]).toBeCloseTo(-9.33, 1);
  });

  it('should not divide by zero when there is no position', () => {
    let result = SecurityUtil.getTimeWeightedReturns([
      {positionValue: 0, netCashFlow: 0, dailyProfit: 0},
      {positionValue: 0, netCashFlow: 0, dailyProfit: 5},
    ]);

    expect(result).toEqual([0, 0]);
  });

  it('should sum the profit of a period without the first day', () => {
    expect(SecurityUtil.getProfitOfPeriod([{dailyProfit: 50}, {dailyProfit: 10}, {dailyProfit: -4}])).toBe(6);
  });
});

describe('SecurityUtil.getReferenceReturns', () => {
  const dates = ['2026-01-01', '2026-01-02', '2026-01-03', '2026-01-04'];

  it('starts at the first price and keeps the last price on days without one', () => {
    const returns = SecurityUtil.getReferenceReturns(dates,
      [{date: '2026-01-02', price: 100}, {date: '2026-01-03', price: 0}, {date: '2026-01-04', price: 110}], null);

    expect(returns[0]).toBeNull();
    expect(returns[1]).toBeCloseTo(0);
    expect(returns[2]).toBeCloseTo(0);
    expect(returns[3]).toBeCloseTo(10);
  });

  it('includes the change of the exchange rate', () => {
    const returns = SecurityUtil.getReferenceReturns(['2026-01-01', '2026-01-02'],
      [{date: '2025-12-31', price: 100}, {date: '2026-01-02', price: 110}],
      [{date: '2026-01-01', price: 1}, {date: '2026-01-02', price: 0.9}]);

    expect(returns[1]).toBeCloseTo(-1);
  });
});
