import {DateRange} from "../date-range";

export default class Budget {
  id: number;
  groupId: number;
  startDate: string;
  endDate: string;
  dateRange: DateRange;
  dateRangeAmount: number;
  budgeted: number;
}
