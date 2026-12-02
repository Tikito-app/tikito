export enum PlannedBudgetValueKind {
  BUDGET = 'BUDGET',
  LOAN = 'LOAN'
}

export class PlannedBudgetValuePart {
  name: string;
  amount: number;
}

/**
 * A planned amount on a date: a value of a budget, or a payment that is still to be done for a loan.
 */
export class PlannedBudgetValue {
  kind: PlannedBudgetValueKind;
  /** The id of the budget or of the loan, depending on the kind */
  sourceId: number;
  /** The name of the budget or of the loan */
  name: string;
  /** For a budget the group it belongs to; for a loan the groups that are linked to it */
  groupIds: number[] = [];
  date: string;
  budgeted: number = 0;
  spent: number = 0;
  /** For a loan the planned amount per loan part */
  parts: PlannedBudgetValuePart[] = [];

  /** Whether the value belongs to one of the groups, or to any group when none are given */
  static isInGroups(value: PlannedBudgetValue, groupIds: number[] | null | undefined): boolean {
    return groupIds == null || groupIds.length == 0 || value.groupIds.some(id => groupIds.includes(id));
  }
}
