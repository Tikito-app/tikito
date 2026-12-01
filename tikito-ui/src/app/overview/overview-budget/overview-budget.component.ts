import {ChangeDetectionStrategy, Component, OnInit} from '@angular/core';
import {NgxEchartsDirective, provideEchartsCore} from "ngx-echarts";
import * as echarts from "echarts/core";
import {TranslatePipe, TranslateService} from "@ngx-translate/core";
import {RouterLink} from "@angular/router";
import {forkJoin} from "rxjs";
import moment from "moment/moment";
import {MoneyApi} from "../../api/money-api";
import {AuthService} from "../../service/auth.service";
import {Util} from "../../util";
import Budget from "../../dto/money/budget";
import MoneyTransactionGroup from "../../dto/money/money-transaction-group";
import {HistoricalBudgetValue} from "../../dto/money/historical-budget-value";

/** One stacked segment: the budgets of one group within one month. */
interface BudgetCell {
  total: number;
  amountPerBudgetId: Map<number, number>;
}

interface GroupSeries {
  key: string;
  name: string;
  color: string;
  cells: BudgetCell[];
}

@Component({
  selector: 'app-overview-budget',
  imports: [
    NgxEchartsDirective,
    TranslatePipe,
    RouterLink
  ],
  templateUrl: './overview-budget.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  providers: [
    provideEchartsCore({echarts}),
  ]
})
export class OverviewBudgetComponent implements OnInit {
  static readonly MONTHS = 12;

  /**
   * Validated categorical palette (fixed order, never cycled). Groups beyond these slots are folded into "Other",
   * which is drawn in a neutral gray.
   */
  static readonly GROUP_COLORS = ['#2a78d6', '#eb6834', '#1baf7a', '#eda100', '#e87ba4', '#008300', '#6250d6'];
  static readonly OTHER_COLOR = '#8a8985';
  static readonly AXIS_FORMAT = new Intl.NumberFormat('en-EN', {style: 'currency', currency: 'EUR', maximumFractionDigits: 0});

  chartOption: any;
  loaded = false;
  hasValues = false;

  constructor(private api: MoneyApi,
              private authService: AuthService,
              private translateService: TranslateService) {
  }

  ngOnInit(): void {
    this.authService.onSystemReady(() => {
      const startDate = moment().startOf('month');
      const endDate = startDate.clone().add(OverviewBudgetComponent.MONTHS, 'months');

      forkJoin([
        this.api.getBudgets(),
        this.api.getMoneyTransactionGroups(),
        this.api.getHistoricalBudgetValues(startDate, endDate)
      ]).subscribe(([budgets, groups, values]) => {
        const months = OverviewBudgetComponent.getMonths(startDate);
        // the endpoint may return values outside the requested range, so filter them here as well
        const valuesInRange = values.filter(value => {
          const date = moment(value.date);
          return date.isSameOrAfter(startDate) && date.isBefore(endDate);
        });

        const series = this.buildSeries(valuesInRange, groups, months);
        this.hasValues = series.length > 0;
        this.chartOption = this.hasValues ? this.generateGraph(series, months, budgets) : null;
        this.loaded = true;
      });
    });
  }

  static getMonths(startDate: moment.Moment): moment.Moment[] {
    return Array.from({length: OverviewBudgetComponent.MONTHS}, (_, i) => startDate.clone().add(i, 'months'));
  }

  /**
   * Sums the budgeted values per transaction group per month, remembering the amount per budget for the tooltip.
   * Groups get a color in a stable order (by name), so a group keeps its color regardless of its amount.
   */
  buildSeries(values: HistoricalBudgetValue[], groups: MoneyTransactionGroup[], months: moment.Moment[]): GroupSeries[] {
    const groupNameById = new Map(groups.map(group => [group.id, group.name]));
    const monthKeys = months.map(month => month.format('YYYY-MM'));
    const cellsPerGroupId = new Map<number, BudgetCell[]>();

    values.forEach(value => {
      const monthIndex = monthKeys.indexOf(moment(value.date).format('YYYY-MM'));
      if (monthIndex < 0) {
        return;
      }
      if (!cellsPerGroupId.has(value.groupId)) {
        cellsPerGroupId.set(value.groupId, OverviewBudgetComponent.emptyCells());
      }
      OverviewBudgetComponent.addToCell(cellsPerGroupId.get(value.groupId)![monthIndex], value.budgetId, value.budgeted);
    });

    const groupIds = Array.from(cellsPerGroupId.keys())
      .sort((a, b) => (groupNameById.get(a) ?? '').localeCompare(groupNameById.get(b) ?? ''));
    const colors = OverviewBudgetComponent.GROUP_COLORS;
    // all groups fit: every group gets its own slot; otherwise keep one slot free and fold the rest into "Other"
    const coloredCount = groupIds.length <= colors.length ? groupIds.length : colors.length - 1;

    const series: GroupSeries[] = groupIds.slice(0, coloredCount).map((groupId, index) => ({
      key: 'group-' + groupId,
      name: groupNameById.get(groupId) ?? ('Group ' + groupId),
      color: colors[index],
      cells: cellsPerGroupId.get(groupId)!
    }));

    const folded = groupIds.slice(coloredCount);
    if (folded.length > 0) {
      const otherCells = OverviewBudgetComponent.emptyCells();
      folded.forEach(groupId => cellsPerGroupId.get(groupId)!.forEach((cell, monthIndex) =>
        cell.amountPerBudgetId.forEach((amount, budgetId) => OverviewBudgetComponent.addToCell(otherCells[monthIndex], budgetId, amount))));
      series.push({
        key: 'other',
        name: this.translateService.instant('overview/budget/other'),
        color: OverviewBudgetComponent.OTHER_COLOR,
        cells: otherCells
      });
    }
    return series;
  }

  generateGraph(series: GroupSeries[], months: moment.Moment[], budgets: Budget[]) {
    const budgetNameById = new Map(budgets.map(budget => [budget.id, budget.name]));
    const translateService = this.translateService;

    return {
      grid: {left: 8, right: 16, top: series.length > 1 ? 48 : 16, bottom: 8, containLabel: true},
      legend: series.length > 1 ? {
        top: 0,
        icon: 'roundRect',
        itemWidth: 12,
        itemHeight: 12,
        textStyle: {color: '#52514e'}
      } : undefined,
      xAxis: {
        type: 'category',
        data: months.map(month => month.format('MMM YYYY')),
        axisTick: {show: false},
        axisLine: {lineStyle: {color: '#d0cfca'}},
        axisLabel: {color: '#52514e'}
      },
      yAxis: {
        type: 'value',
        splitLine: {lineStyle: {color: '#eeede9'}},
        axisLabel: {color: '#52514e', formatter: (value: number) => OverviewBudgetComponent.AXIS_FORMAT.format(value)}
      },
      series: series.map(group => ({
        id: group.key,
        name: group.name,
        type: 'bar',
        stack: 'budget',
        barMaxWidth: 40,
        color: group.color,
        // a 1px surface-colored border on each side gives a 2px gap between stacked segments
        itemStyle: {borderColor: '#ffffff', borderWidth: 1},
        emphasis: {focus: 'series'},
        data: group.cells.map(cell => cell.total == 0 ? null : cell.total)
      })),
      tooltip: {
        trigger: 'item',
        confine: true,
        formatter(params: any): string {
          const group = series[params.seriesIndex];
          const cell = group.cells[params.dataIndex];
          let html = `<b>${OverviewBudgetComponent.escape(group.name)}</b> · ${OverviewBudgetComponent.escape(params.name)}<br/>`;
          Array.from(cell.amountPerBudgetId.entries())
            .sort((a, b) => Math.abs(b[1]) - Math.abs(a[1]))
            .forEach(([budgetId, amount]) => {
              const budgetName = budgetNameById.get(budgetId) ?? ('Budget ' + budgetId);
              html += `${OverviewBudgetComponent.escape(budgetName)}<span style="float: right; margin-left: 20px;">${Util.currencyFormat(amount)}</span><br/>`;
            });
          if (cell.amountPerBudgetId.size > 1) {
            html += `<span style="border-top: 1px solid #d0cfca; display: block; margin-top: 2px;">${translateService.instant('total')}<span style="float: right; margin-left: 20px;">${Util.currencyFormat(cell.total)}</span></span>`;
          }
          return html;
        }
      }
    };
  }

  private static emptyCells(): BudgetCell[] {
    return Array.from({length: OverviewBudgetComponent.MONTHS}, () => ({total: 0, amountPerBudgetId: new Map<number, number>()}));
  }

  private static addToCell(cell: BudgetCell, budgetId: number, amount: number) {
    cell.total += amount;
    cell.amountPerBudgetId.set(budgetId, (cell.amountPerBudgetId.get(budgetId) ?? 0) + amount);
  }

  /** Budget and group names are user input and the tooltip is rendered as HTML. */
  static escape(value: string): string {
    return (value ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }
}
