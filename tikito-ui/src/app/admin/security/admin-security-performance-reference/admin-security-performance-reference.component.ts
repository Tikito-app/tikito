import {ChangeDetectionStrategy, Component, OnInit} from '@angular/core';
import {FormControl, FormGroup, ReactiveFormsModule, Validators} from "@angular/forms";
import {Router} from "@angular/router";
import {MatButton} from "@angular/material/button";
import {MatCard, MatCardContent, MatCardHeader, MatCardTitle} from "@angular/material/card";
import {MatFormField, MatLabel} from "@angular/material/form-field";
import {MatIcon} from "@angular/material/icon";
import {MatInput} from "@angular/material/input";
import {TranslatePipe} from "@ngx-translate/core";
import {AdminApi} from "../../../api/admin-api";
import {AuthService} from "../../../service/auth.service";
import {DialogService} from "../../../service/dialog.service";
import {CacheService} from "../../../service/cache-service";
import {SecurityPerformanceReference} from "../../../dto/security/security-performance-reference";

@Component({
  selector: 'app-admin-security-performance-reference',
  imports: [
    MatButton,
    MatCard,
    MatCardContent,
    MatCardHeader,
    MatCardTitle,
    MatFormField,
    MatIcon,
    MatInput,
    MatLabel,
    ReactiveFormsModule,
    TranslatePipe
  ],
  templateUrl: './admin-security-performance-reference.component.html',
  changeDetection: ChangeDetectionStrategy.Eager
})
export class AdminSecurityPerformanceReferenceComponent implements OnInit {
  references: SecurityPerformanceReference[] = [];
  form = new FormGroup({
    name: new FormControl('', Validators.required),
    isin: new FormControl('', Validators.required),
    symbol: new FormControl(''),
  });

  constructor(private api: AdminApi,
              private router: Router,
              private authService: AuthService,
              private dialogService: DialogService) {
  }

  ngOnInit() {
    this.authService.onSystemReady(() => {
      this.loadReferences();
    });
  }

  loadReferences() {
    this.api.getSecurityPerformanceReferences().subscribe(references => this.references = references);
  }

  onAddClicked() {
    if (this.form.invalid) {
      return;
    }
    this.api.createSecurityPerformanceReference(this.form.value.name!, this.form.value.isin!.trim(), (this.form.value.symbol ?? '').trim()).subscribe(() => {
      this.form.reset();
      this.loadReferences();
    });
  }

  onDeleteClicked(reference: SecurityPerformanceReference) {
    this.dialogService.deleteConfirmation().subscribe(() => {
      this.api.deleteSecurityPerformanceReference(reference.id).subscribe(() => this.loadReferences());
    });
  }

  getCurrencyName(currencyId: number): string {
    return CacheService.getCurrencyById(currencyId)?.name ?? '';
  }

  protected readonly CacheService = CacheService;

  routeToSecurities() {
    this.router.navigate(['/admin/security']);
  }
}
