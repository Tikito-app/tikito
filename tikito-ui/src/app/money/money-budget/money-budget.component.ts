import {AfterViewInit, ChangeDetectionStrategy, Component, ViewChild} from '@angular/core';
import {TranslatePipe} from "@ngx-translate/core";
import {MatCard, MatCardContent, MatCardHeader} from "@angular/material/card";
import {
  MatCell,
  MatCellDef,
  MatColumnDef,
  MatHeaderCell,
  MatHeaderCellDef,
  MatHeaderRow,
  MatHeaderRowDef,
  MatNoDataRow,
  MatRow,
  MatRowDef,
  MatTable,
  MatTableDataSource
} from "@angular/material/table";
import {MatIcon} from "@angular/material/icon";
import {MatFabButton} from "@angular/material/button";
import {MatFormField, MatLabel} from "@angular/material/form-field";
import {MatInput} from "@angular/material/input";
import {Router} from "@angular/router";
import {MoneySettingsMenuComponent} from "../money-settings-menu/money-settings-menu.component";
import {PaginatorComponent} from "../../components/paginator/paginator.component";
import {CurrencyComponent} from "../../components/currency/currency.component";
import {MoneyApi} from "../../api/money-api";
import {AuthService} from "../../service/auth.service";
import Budget from "../../dto/money/budget";
import MoneyTransactionGroup from "../../dto/money/money-transaction-group";
import {forkJoin} from "rxjs";

@Component({
  selector: 'app-money-budget',
  imports: [
    TranslatePipe,
    MatCard,
    MatCardHeader,
    MatCardContent,
    MatTable,
    MatColumnDef,
    MatHeaderCell,
    MatCell,
    MatHeaderRow,
    MatRow,
    MatHeaderRowDef,
    MatHeaderCellDef,
    MatCellDef,
    MatRowDef,
    MatNoDataRow,
    MatIcon,
    MatFabButton,
    MatFormField,
    MatLabel,
    MatInput,
    PaginatorComponent,
    CurrencyComponent,
    MoneySettingsMenuComponent
  ],
  templateUrl: './money-budget.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  providers: [TranslatePipe]
})
export class MoneyBudgetComponent implements AfterViewInit {
  displayedColumns: string[] = ['group', 'budgeted', 'dateRange', 'startDate', 'endDate'];
  dataSource: MatTableDataSource<Budget>;
  budgets: Budget[] = [];
  groupsById = new Map<number, MoneyTransactionGroup>();
  loaded = false;

  @ViewChild(PaginatorComponent) paginator: PaginatorComponent;

  constructor(private router: Router,
              private authService: AuthService,
              private api: MoneyApi) {
  }

  ngAfterViewInit() {
    this.authService.onSystemReady(() => {
      forkJoin([this.api.getBudgets(), this.api.getMoneyTransactionGroups()]).subscribe(([budgets, groups]) => {
        groups.forEach(group => this.groupsById.set(group.id, group));
        this.budgets = budgets;
        this.dataSource = new MatTableDataSource<Budget>(budgets);
        this.dataSource.filterPredicate = (budget, filter) => this.getGroupName(budget).toLowerCase().includes(filter);
        this.loaded = true;
        setTimeout(() => {
          if (this.paginator) {
            this.dataSource.paginator = this.paginator.getPaginator();
          }
        });
      });
    });
  }

  getGroupName(budget: Budget): string {
    return this.groupsById.get(budget.groupId)?.name ?? '';
  }

  applyFilter(event: Event) {
    const filterValue = (event.target as HTMLInputElement).value;
    this.dataSource.filter = filterValue.trim().toLowerCase();
    if (this.dataSource.paginator) {
      this.dataSource.paginator.firstPage();
    }
  }

  onAddBudgetButtonClicked() {
    this.router.navigate(['/money/budget/create']);
  }

  onRowClicked(budget: Budget) {
    this.router.navigate(['/money/budget/' + budget.id]);
  }
}
