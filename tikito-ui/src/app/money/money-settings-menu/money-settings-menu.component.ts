import {ChangeDetectionStrategy, Component} from '@angular/core';
import {MatAnchor, MatButton} from "@angular/material/button";
import {MatIcon} from "@angular/material/icon";
import {Router} from "@angular/router";
import {TranslatePipe} from "@ngx-translate/core";

@Component({
  selector: 'app-money-settings-menu',
  imports: [
    MatAnchor,
    MatButton,
    MatIcon,
    TranslatePipe
  ],
  templateUrl: './money-settings-menu.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
  providers: [TranslatePipe]
})
export class MoneySettingsMenuComponent {

  constructor(private router: Router) {
  }

  routeToMoney() {
    this.router.navigate(['/money-transaction']);
  }

  routeToTransactionGroups() {
    this.router.navigate(['/money/transaction-group']);
  }

  routeToBudget() {
    this.router.navigate(['/money/budget']);
  }
}
