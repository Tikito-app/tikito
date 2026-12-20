import {AfterViewInit, ChangeDetectionStrategy, Component, Input, OnChanges, ViewChild} from '@angular/core';
import {DatePipe} from "@angular/common";
import {
  MatCell,
  MatCellDef,
  MatColumnDef,
  MatHeaderCell,
  MatHeaderCellDef,
  MatHeaderRow,
  MatHeaderRowDef,
  MatRow,
  MatRowDef,
  MatTable,
  MatTableDataSource
} from "@angular/material/table";
import {MatCard, MatCardHeader} from "@angular/material/card";
import {TranslatePipe} from "@ngx-translate/core";
import {PaginatorComponent} from "../../components/paginator/paginator.component";
import {LoanValue} from "../../dto/loan-value";
import {Util} from "../../util";

export interface LoanHistoryRow {
  date: string;
  interestPercentage: number | null;
  interestPaidThisPeriod: number;
  loanPaidThisPeriod: number;
  totalPaidThisPeriod: number;
  amountRemaining: number;
  interestRemaining: number;
  repaymentRemaining: number;
  interestPaid: number;
  loanPaid: number;
  simulated: boolean;
}

@Component({
  selector: 'app-loan-history-table',
  imports: [
    DatePipe,
    MatCard,
    MatCardHeader,
    MatCell,
    MatCellDef,
    MatColumnDef,
    MatHeaderCell,
    MatHeaderCellDef,
    MatHeaderRow,
    MatHeaderRowDef,
    MatRow,
    MatRowDef,
    MatTable,
    PaginatorComponent,
    TranslatePipe
  ],
  templateUrl: './loan-history-table.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './loan-history-table.component.scss'
})
export class LoanHistoryTableComponent implements OnChanges, AfterViewInit {
  /** The values of one loan part, or the values of all parts of the loan (they are summed per date). */
  @Input() values: LoanValue[] = [];
  @Input() currencyId: number;

  displayedColumns: string[] = [
    'date',
    'interest-percentage',
    'interest-paid-this-period',
    'loan-paid-this-period',
    'total-paid-this-period',
    'amount-remaining',
    'interest-remaining',
    'repayment-remaining',
    'interest-paid',
    'loan-paid'
  ];
  dataSource = new MatTableDataSource<LoanHistoryRow>([]);

  @ViewChild(PaginatorComponent) paginator: PaginatorComponent;

  ngOnChanges() {
    this.dataSource.data = LoanHistoryTableComponent.toRows(this.values);
  }

  ngAfterViewInit() {
    this.dataSource.paginator = this.paginator.getPaginator();
  }

  /**
   * Sums the values per date. The interest percentage is only shown when all values on that date have the same one,
   * so it is empty when parts with different interests are summed.
   */
  static toRows(values: LoanValue[]): LoanHistoryRow[] {
    const rowsByDate = new Map<string, LoanHistoryRow>();
    values.forEach(value => {
      let row = rowsByDate.get(value.date);
      if (row == null) {
        row = {
          date: value.date,
          interestPercentage: value.interestPercentage,
          interestPaidThisPeriod: 0,
          loanPaidThisPeriod: 0,
          totalPaidThisPeriod: 0,
          amountRemaining: 0,
          interestRemaining: 0,
          repaymentRemaining: 0,
          interestPaid: 0,
          loanPaid: 0,
          simulated: false
        };
        rowsByDate.set(value.date, row);
      } else if (row.interestPercentage != value.interestPercentage) {
        row.interestPercentage = null;
      }
      row.interestPaidThisPeriod += value.interestPaidThisPeriod;
      row.loanPaidThisPeriod += value.loanPaidThisPeriod;
      row.totalPaidThisPeriod += value.interestPaidThisPeriod + value.loanPaidThisPeriod;
      row.amountRemaining += value.amountRemaining;
      row.interestRemaining += value.interestRemaining;
      row.repaymentRemaining += value.repaymentRemaining;
      row.interestPaid += value.interestPaid;
      row.loanPaid += value.loanPaid;
      row.simulated = row.simulated || value.simulated;
    });
    // the oldest period first
    return Array.from(rowsByDate.values()).sort((a, b) => a.date.localeCompare(b.date));
  }

  protected readonly Util = Util;
}
