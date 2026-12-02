import {Observable} from "rxjs";
import MoneyTransactionGroup from "../dto/money/money-transaction-group";
import {HttpService} from "../service/http.service";
import {HttpRequestData} from "../dto/http-request-data";
import {Injectable} from "@angular/core";
import MoneyTransaction from "../dto/money/money-transaction";
import MoneyTransactionGroupQualifier from "../dto/money/money-transaction-group-qualifier";
import {MoneyTransactionsFilter} from "../dto/money/money-transactions-filter";
import {AggregatedHistoricalMoneyHoldingValue} from "../dto/money/aggregated-historical-money-holding-value";
import {MoneyTransactionImportLine} from "../dto/money/money-transaction-import-line";
import {MoneyTransactionGroupType} from "../dto/money-transaction-group-type";
import {MoneyHolding} from "../dto/money-holding";
import {DateRange} from "../dto/date-range";
import moment from "moment";
import {PlannedBudgetValue} from "../dto/money/planned-budget-value";
import {HttpParams} from "@angular/common/http";
import {Util} from "../util";
import {HistoricalMoneyHoldingValue} from "../dto/money/historical-money-holding-value";
import Budget from "../dto/money/budget";

@Injectable({
  providedIn: 'root'
})
export class MoneyApi {

  constructor(private http: HttpService) {
  }

  getMoneyTransactionGroups(): Observable<MoneyTransactionGroup[]> {
    return this.http.httpGetList<MoneyTransactionGroup>(MoneyTransactionGroup, new HttpRequestData()
      .withUrl('/api/money/transactions-group'));
  }

  getMoneyTransactionGroup(groupId: number): Observable<MoneyTransactionGroup> {
    return this.http.httpGetSingle<MoneyTransactionGroup>(MoneyTransactionGroup, new HttpRequestData()
      .withUrl('/api/money/transactions-group/' + groupId + '/details'));
  }

  getAggregatedHistoricalMoneyHoldingValues(): Observable<AggregatedHistoricalMoneyHoldingValue[]> {
    return this.http.httpGetList<AggregatedHistoricalMoneyHoldingValue>(AggregatedHistoricalMoneyHoldingValue, new HttpRequestData()
      .withUrl('/api/money/holding/aggregated-historical-values'));
  }

  getTransactions(filter: MoneyTransactionsFilter): Observable<MoneyTransaction[]> {
    return this.http.httpPostList<MoneyTransaction>(MoneyTransaction, new HttpRequestData()
      .withUrl('/api/money/transaction')
      .withBody(filter));
  }

  getTransactionsForLoans(): Observable<MoneyTransaction[]> {
    return this.http.httpGetList<MoneyTransaction>(MoneyTransaction, new HttpRequestData()
      .withUrl('/api/money/transaction/loan'));
  }

  createOrUpdateMoneyTransactionGroup(id: number | null,
                                      name: string,
                                      groupTypes: MoneyTransactionGroupType[],
                                      qualifiers: MoneyTransactionGroupQualifier[],
                                      accountIds: number[]): Observable<MoneyTransactionGroup> {
    return this.http.httpPost<MoneyTransactionGroup>(new HttpRequestData()
      .withUrl('/api/money/transactions-group')
      .withBody({
        id: id,
        name: name,
        groupTypes: groupTypes,
        qualifiers: qualifiers,
        accountIds: accountIds,
      }));
  }

  getBudgets(): Observable<Budget[]> {
    return this.http.httpGetList<Budget>(Budget, new HttpRequestData()
      .withUrl('/api/money/budget'));
  }

  getBudget(budgetId: number): Observable<Budget> {
    return this.http.httpGetSingle<Budget>(Budget, new HttpRequestData()
      .withUrl('/api/money/budget/' + budgetId));
  }

  createOrUpdateBudget(id: number | null,
                       name: string,
                       groupId: number,
                       startDate: string,
                       endDate: string,
                       budgeted: number,
                       dateRange: DateRange,
                       dateRangeAmount: number): Observable<Budget> {
    return this.http.httpPost<Budget>(new HttpRequestData()
      .withUrl('/api/money/budget')
      .withBody({
        id: id,
        name: name,
        groupId: groupId,
        startDate: Util.toLocalDate(startDate),
        endDate: Util.toLocalDate(endDate),
        budgeted: budgeted,
        dateRange: dateRange,
        dateRangeAmount: dateRangeAmount,
      }));
  }

  deleteBudget(id: number) {
    return this.http.httpDelete(new HttpRequestData().withUrl('/api/money/budget/' + id));
  }

  deleteMoneyTransactionGroup(id: number) {
    return this.http.httpDelete(new HttpRequestData().withUrl('/api/money/transactions-group/' + id))
  }

  importFile(accountId: number, file: File, dryRun: boolean, customHeaderConfig: any, debitCreditValue: string, timestampFormat: string, timeFormat: string, csvSeparator: string): Observable<MoneyTransactionImportLine[]> {
    const formData = new FormData();
    formData.append("file", file);
    formData.append("csv-separator", csvSeparator);
    formData.append("timestamp-format", timestampFormat);
    formData.append("time-format", timeFormat);
    formData.append("credit-indication", debitCreditValue);
    formData.append("header-config", JSON.stringify(customHeaderConfig));
    formData.append('dryRun', dryRun ? 'true' : 'false')

    return this.http.httpPost<MoneyTransactionImportLine[]>(new HttpRequestData()
      .withUrl('/api/money/transaction/' + accountId + '/import')
      .withBody(formData));
  }

  deleteMoneyTransaction(transactionId: number) {
    return this.http.httpDelete(new HttpRequestData()
      .withUrl('/api/money/transaction/' + transactionId));
  }

  setTransactionGroup(transactionId: number, groupId: number | null): Observable<MoneyTransaction> {
    let body: any = {
      transactionId: transactionId
    };

    if (groupId != null) {
      body['groupId'] = groupId;
    }

    return this.http.httpPostSingle(MoneyTransaction, new HttpRequestData()
      .withUrl('/api/money/transaction/set-group-id')
      .withBody(body));
  }

  createOrUpdateTransaction(transactionId: number,
                            accountId: number,
                            counterpartyAccountName: string,
                            counterpartyAccountNumber: string,
                            timestamp: string,
                            amount: number,
                            finalBalance: number,
                            description: string,
                            currencyId: number,
                            groupId: number,
                            loanId: number,
                            exchangeRate: number): Observable<MoneyTransaction> {
    let body: any = {};
    if (transactionId != null) {
      body.id = transactionId;
    }
    body.accountId = accountId;
    body.counterpartyAccountName = counterpartyAccountName;
    body.counterpartyAccountNumber = counterpartyAccountNumber;
    body.timestamp = timestamp;
    body.amount = amount;
    body.finalBalance = finalBalance;
    body.description = description;
    body.currencyId = currencyId;
    body.groupId = groupId;
    body.loanId = loanId;
    body.exchangeRate = exchangeRate;
    return this.http.httpPostSingle(MoneyTransaction, new HttpRequestData()
      .withBody(body)
      .withUrl('/api/money/transaction/create-or-update'));
  }

  getHoldings(): Observable<MoneyHolding[]> {
    return this.http.httpGetList<MoneyHolding>(MoneyHolding, new HttpRequestData()
      .withUrl('/api/money/holding'));
  }

  /**
   * The budget values and the payments that are still planned for loans. The start date is inclusive, the end date
   * exclusive. Without an end date, loan payments are limited to two years ahead.
   */
  getPlannedBudgetValues(startDate: moment.Moment | null, endDate: moment.Moment | null): Observable<PlannedBudgetValue[]> {
    let params = new HttpParams();
    if (startDate != null) {
      params = params.set('startDate', startDate.format('YYYY-MM-DD'));
    }
    if (endDate != null) {
      params = params.set('endDate', endDate.format('YYYY-MM-DD'));
    }
    return this.http.httpGetList<PlannedBudgetValue>(PlannedBudgetValue,
      new HttpRequestData().withUrl('/api/money/budget/planned').withParams(params));
  }

  getHistoricalMoneyValues(filter: MoneyTransactionsFilter): Observable<HistoricalMoneyHoldingValue[]> {
      return this.http.httpPostList<HistoricalMoneyHoldingValue>(HistoricalMoneyHoldingValue, new HttpRequestData()
        .withUrl('/api/money/historical-values')
        .withBody(filter));
    }
}
