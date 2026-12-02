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
import MoneyTransactionGroup from "../../dto/money/money-transaction-group";
import {PlannedBudgetValue, PlannedBudgetValueKind} from "../../dto/money/planned-budget-value";

/**
 * One stacked segment: everything planned for one group (its budgets) or for one loan (its parts) within one month.
 * The entries are what is listed in the tooltip.
 */
interface BudgetCell {
  total: number;
  amountPerEntry: Map<string, { label: string, amount: number }>;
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
        this.api.getMoneyTransactionGroups(),
        this.api.getPlannedBudgetValues(startDate, endDate)
      ]).subscribe(([groups, values]) => {
        const months = OverviewBudgetComponent.getMonths(startDate);
        // the endpoint may return values outside the requested range, so filter them here as well
        const valuesInRange = values.filter(value => {
          const date = moment(value.date);
          return date.isSameOrAfter(startDate) && date.isBefore(endDate);
        });

        const series = this.buildSeries(valuesInRange, groups, months);
        this.hasValues = series.length > 0;
        this.chartOption = this.hasValues ? this.generateGraph(series, months) : null;
        this.loaded = true;
      });
    });
  }

  static getMonths(startDate: moment.Moment): moment.Moment[] {
    return Array.from({length: OverviewBudgetComponent.MONTHS}, (_, i) => startDate.clone().add(i, 'months'));
  }

  /**
   * Sums the planned values per month: per transaction group for budgets, and per loan for loan payments. Within a
   * stacked segment the individual budgets (or loan parts) are remembered for the tooltip.
   * Series get a color in a stable order (by name), so a series keeps its color regardless of its amount.
   */
  buildSeries(values: PlannedBudgetValue[], groups: MoneyTransactionGroup[], months: moment.Moment[]): GroupSeries[] {
    const groupNameById = new Map(groups.map(group => [group.id, group.name]));
    const monthKeys = months.map(month => month.format('YYYY-MM'));
    const entities = new Map<string, { name: string, cells: BudgetCell[] }>();

    values.forEach(value => {
      const monthIndex = monthKeys.indexOf(moment(value.date).format('YYYY-MM'));
      if (monthIndex < 0) {
        return;
      }
      const isLoan = value.kind == PlannedBudgetValueKind.LOAN;
      const groupId = value.groupIds[0];
      const key = isLoan ? 'loan-' + value.sourceId : 'group-' + groupId;
      if (!entities.has(key)) {
        entities.set(key, {
          name: isLoan ? value.name : (groupNameById.get(groupId) ?? ('Group ' + groupId)),
          cells: OverviewBudgetComponent.emptyCells()
        });
      }
      const cell = entities.get(key)!.cells[monthIndex];
      if (isLoan) {
        value.parts.forEach(part => OverviewBudgetComponent.addToCell(cell, 'part-' + part.name, part.name, part.amount));
      } else {
        OverviewBudgetComponent.addToCell(cell, 'budget-' + value.sourceId, value.name, value.budgeted);
      }
    });

    const keys = Array.from(entities.keys())
      .sort((a, b) => entities.get(a)!.name.localeCompare(entities.get(b)!.name));
    const colors = OverviewBudgetComponent.GROUP_COLORS;
    // all fit: every series gets its own slot; otherwise keep one slot free and fold the rest into "Other"
    const coloredCount = keys.length <= colors.length ? keys.length : colors.length - 1;

    const series: GroupSeries[] = keys.slice(0, coloredCount).map((key, index) => ({
      key: key,
      name: entities.get(key)!.name,
      color: colors[index],
      cells: entities.get(key)!.cells
    }));

    const folded = keys.slice(coloredCount);
    if (folded.length > 0) {
      const otherCells = OverviewBudgetComponent.emptyCells();
      folded.forEach(key => entities.get(key)!.cells.forEach((cell, monthIndex) =>
        cell.amountPerEntry.forEach((entry, entryKey) => OverviewBudgetComponent.addToCell(otherCells[monthIndex], key + '/' + entryKey, entry.label, entry.amount))));
      series.push({
        key: 'other',
        name: this.translateService.instant('overview/budget/other'),
        color: OverviewBudgetComponent.OTHER_COLOR,
        cells: otherCells
      });
    }
    return series;
  }

  generateGraph(series: GroupSeries[], months: moment.Moment[]) {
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
          Array.from(cell.amountPerEntry.values())
            .sort((a, b) => Math.abs(b.amount) - Math.abs(a.amount))
            .forEach(entry => {
              html += `${OverviewBudgetComponent.escape(entry.label)}<span style="float: right; margin-left: 20px;">${Util.currencyFormat(entry.amount)}</span><br/>`;
            });
          if (cell.amountPerEntry.size > 1) {
            html += `<span style="border-top: 1px solid #d0cfca; display: block; margin-top: 2px;">${translateService.instant('total')}<span style="float: right; margin-left: 20px;">${Util.currencyFormat(cell.total)}</span></span>`;
          }
          return html;
        }
      }
    };
  }

  private static emptyCells(): BudgetCell[] {
    return Array.from({length: OverviewBudgetComponent.MONTHS}, () => ({total: 0, amountPerEntry: new Map<string, { label: string, amount: number }>()}));
  }

  private static addToCell(cell: BudgetCell, entryKey: string, label: string, amount: number) {
    cell.total += amount;
    const existing = cell.amountPerEntry.get(entryKey);
    cell.amountPerEntry.set(entryKey, {label: label, amount: (existing?.amount ?? 0) + amount});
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
