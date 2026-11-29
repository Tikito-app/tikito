import {ChangeDetectionStrategy, Component, OnInit} from '@angular/core';
import {MatCard, MatCardContent, MatCardHeader, MatCardTitle} from "@angular/material/card";
import {FormControl, FormGroup, ReactiveFormsModule, Validators} from "@angular/forms";
import {MatError, MatFormField, MatHint, MatLabel, MatSuffix} from "@angular/material/form-field";
import {MatIcon} from "@angular/material/icon";
import {MatInput} from "@angular/material/input";
import {MatButton} from "@angular/material/button";
import {MatOption, provideNativeDateAdapter} from "@angular/material/core";
import {MatSelect} from "@angular/material/select";
import {MatDatepicker, MatDatepickerInput, MatDatepickerToggle} from "@angular/material/datepicker";
import {TranslatePipe} from "@ngx-translate/core";
import {ActivatedRoute, Router} from "@angular/router";
import {MoneyApi} from "../../api/money-api";
import {AuthService} from "../../service/auth.service";
import {Util} from "../../util";
import Budget from "../../dto/money/budget";
import MoneyTransactionGroup from "../../dto/money/money-transaction-group";
import {MoneySettingsMenuComponent} from "../money-settings-menu/money-settings-menu.component";

@Component({
  selector: 'app-money-budget-form',
  imports: [
    MatCard,
    MatCardHeader,
    MatCardTitle,
    MatCardContent,
    ReactiveFormsModule,
    MatFormField,
    MatLabel,
    MatError,
    MatHint,
    MatSuffix,
    MatIcon,
    MatInput,
    MatButton,
    MatOption,
    MatSelect,
    MatDatepicker,
    MatDatepickerInput,
    MatDatepickerToggle,
    TranslatePipe,
    MoneySettingsMenuComponent
  ],
  templateUrl: './money-budget-form.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  providers: [provideNativeDateAdapter()]
})
export class MoneyBudgetFormComponent implements OnInit {
  form: FormGroup;
  budget: Budget | null = null;
  budgetId: number;
  groups: MoneyTransactionGroup[] = [];

  constructor(private api: MoneyApi,
              private router: Router,
              private authService: AuthService,
              private route: ActivatedRoute) {
  }

  ngOnInit() {
    this.authService.onSystemReady(() => {
      this.budgetId = Util.getIdFromRoute(this.route, 'budgetId');
      this.api.getMoneyTransactionGroups().subscribe(groups => {
        this.groups = groups;
        this.reset();
      });
    });
  }

  reset() {
    this.form = new FormGroup({
      name: new FormControl<string>('', Validators.required),
      groupId: new FormControl<number | null>(null, Validators.required),
      budgeted: new FormControl<number | null>(null, Validators.required),
      dateRange: new FormControl<string | null>(null, Validators.required),
      dateRangeAmount: new FormControl<number | null>(1, [Validators.required, Validators.min(-1)]),
      startDate: new FormControl<any>(''),
      endDate: new FormControl<any>(''),
    });
    if (this.budgetId != 0) {
      this.api.getBudget(this.budgetId).subscribe(budget => {
        this.budget = budget;
        this.form.setValue({
          name: budget.name,
          groupId: budget.groupId,
          budgeted: budget.budgeted,
          dateRange: budget.dateRange,
          dateRangeAmount: budget.dateRangeAmount,
          startDate: budget.startDate ?? '',
          endDate: budget.endDate ?? '',
        });
      });
    } else {
      this.budget = new Budget();
    }
  }

  onSaveButtonClicked() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.api.createOrUpdateBudget(
      this.budgetId == 0 ? null : this.budgetId,
      this.form.value.name,
      this.form.value.groupId,
      this.form.value.startDate,
      this.form.value.endDate,
      this.form.value.budgeted,
      this.form.value.dateRange,
      this.form.value.dateRangeAmount
    ).subscribe(() => this.routeToList());
  }

  onDeleteButtonClicked() {
    if (this.budgetId != 0) {
      this.api.deleteBudget(this.budgetId).subscribe(() => this.routeToList());
    } else {
      this.routeToList();
    }
  }

  routeToList() {
    this.router.navigate(['/money/budget']);
  }

  protected readonly Util = Util;
}
