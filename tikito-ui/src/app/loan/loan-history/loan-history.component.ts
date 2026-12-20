import {ChangeDetectionStrategy, Component, OnInit} from '@angular/core';
import {MatButton} from "@angular/material/button";
import {MatIcon} from "@angular/material/icon";
import {MatTab, MatTabGroup} from "@angular/material/tabs";
import {ActivatedRoute, Router} from "@angular/router";
import {TranslatePipe} from "@ngx-translate/core";
import {AuthService} from "../../service/auth.service";
import {LoanApi} from "../../api/loan-api";
import {Loan} from "../../dto/loan";
import {LoanValue} from "../../dto/loan-value";
import {Util} from "../../util";
import {LoanHistoryTableComponent} from "../loan-history-table/loan-history-table.component";

@Component({
  selector: 'app-loan-history',
  imports: [
    MatButton,
    MatIcon,
    MatTab,
    MatTabGroup,
    TranslatePipe,
    LoanHistoryTableComponent
  ],
  templateUrl: './loan-history.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  styleUrl: './loan-history.component.scss'
})
export class LoanHistoryComponent implements OnInit {
  loan: Loan;
  loanId: number;
  values: LoanValue[] = [];
  valuesPerPart: { [loanPartId: number]: LoanValue[] } = {};
  currencyId: number;

  constructor(private api: LoanApi,
              private authService: AuthService,
              private router: Router,
              private route: ActivatedRoute) {
  }

  ngOnInit() {
    this.authService.onSystemReady(() => {
      this.loanId = Util.getIdFromRoute(this.route, 'loanId');
      this.api.getLoan(this.loanId).subscribe(loan => {
        this.loan = loan;
        // the parts of one loan are summed, so we use the currency of the first part
        this.currencyId = loan.loanParts.length > 0 ? loan.loanParts[0].currencyId : 47;
        this.api.getLoanValues().subscribe(values => {
          this.values = values.filter(value => value.loanId == this.loanId);
          this.valuesPerPart = {};
          this.values.forEach(value => {
            (this.valuesPerPart[value.loanPartId] ??= []).push(value);
          });
        });
      });
    });
  }

  onBackButtonClicked() {
    this.router.navigate(['/loan/' + this.loanId]);
  }
}
