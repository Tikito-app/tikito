package org.tikito.service.money;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;
import org.tikito.config.TestcontainersConfiguration;
import org.tikito.controller.request.CreateOrUpdateBudgetRequest;
import org.tikito.dto.DateRange;
import org.tikito.dto.money.BudgetDto;
import org.tikito.dto.money.HistoricalBudgetValueDto;
import org.tikito.entity.money.MoneyTransaction;
import org.tikito.service.BaseIntegrationTest;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@ContextConfiguration(classes = TestcontainersConfiguration.class)
class BudgetServiceTest extends BaseIntegrationTest {

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private MoneyTransactionGroupService groupService;

    @BeforeEach
    public void setup() {
        withDefaultCurrencies();
        withDefaultUserAccount();
        withDefaultAccounts();
        withDefaultMoneyTransactionGroups();
        loginWithDefaultUser();
    }

    @Test
    void testCreateBudget() {
        final BudgetDto dto = budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_REGEX.getId(), 250.0));

        assertTrue(dto.getId() > 0);
        assertEquals(DEFAULT_USER_ACCOUNT.getId(), dto.getUserId());
        assertEquals("Budget 250.0", dto.getName());
        assertEquals(TRANSACTION_GROUP_REGEX.getId(), dto.getGroupId());
        assertEquals(LocalDate.of(2025, 1, 1), dto.getStartDate());
        assertEquals(DateRange.MONTH, dto.getDateRange());
        assertEquals(1, dto.getDateRangeAmount());
        assertEquals(250.0, dto.getBudgeted());
        assertEquals(1, budgetService.getBudgets(DEFAULT_USER_ACCOUNT.getId()).size());
    }

    @Test
    void testUpdateBudget() {
        final BudgetDto created = budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_REGEX.getId(), 250.0));
        final BudgetDto updated = budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(created.getId(), TRANSACTION_GROUP_CLUSTER.getId(), 300.0));

        assertEquals(created.getId(), updated.getId());
        assertEquals(TRANSACTION_GROUP_CLUSTER.getId(), updated.getGroupId());
        assertEquals(300.0, updated.getBudgeted());
        assertEquals("Budget 300.0", updated.getName());
        assertEquals(1, budgetService.getBudgets(DEFAULT_USER_ACCOUNT.getId()).size());
    }

    @Test
    void testCreateBudgetWithUnknownGroupFails() {
        assertThrows(NoSuchElementException.class, () ->
                budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, -1L, 250.0)));
    }

    @Test
    void testCannotAccessBudgetOfOtherUser() {
        final BudgetDto created = budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_REGEX.getId(), 250.0));

        assertThrows(NoSuchElementException.class, () -> budgetService.getBudget(DEFAULT_USER_ACCOUNT.getId() + 1, created.getId()));
        assertTrue(budgetService.getBudgets(DEFAULT_USER_ACCOUNT.getId() + 1).isEmpty());
    }

    @Test
    void testDeleteBudget() {
        final BudgetDto created = budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_REGEX.getId(), 250.0));
        budgetService.deleteBudget(DEFAULT_USER_ACCOUNT.getId(), created.getId());

        assertTrue(budgetService.getBudgets(DEFAULT_USER_ACCOUNT.getId()).isEmpty());
    }

    @Test
    void testDeletingGroupDeletesItsBudgets() {
        budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_REGEX.getId(), 250.0));
        budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_CLUSTER.getId(), 100.0));

        groupService.deleteGroup(DEFAULT_USER_ACCOUNT.getId(), TRANSACTION_GROUP_REGEX.getId());

        assertTrue(budgetService.getHistoricalBudgets(DEFAULT_USER_ACCOUNT.getId(), null, null)
                .stream()
                .noneMatch(value -> value.getGroupId() == TRANSACTION_GROUP_REGEX.getId()));
        assertFalse(budgetService.getHistoricalBudgets(DEFAULT_USER_ACCOUNT.getId(), null, null).isEmpty());

        assertEquals(1, budgetService.getBudgets(DEFAULT_USER_ACCOUNT.getId()).size());
        assertEquals(TRANSACTION_GROUP_CLUSTER.getId(), budgetService.getBudgets(DEFAULT_USER_ACCOUNT.getId()).getFirst().getGroupId());
    }

    @Test
    void testHistoricalValuesAreGeneratedPerBudget() {
        final BudgetDto first = budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_REGEX.getId(), 250.0));
        final BudgetDto second = budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request(null, TRANSACTION_GROUP_REGEX.getId(), 100.0));

        final List<HistoricalBudgetValueDto> values = budgetService.getHistoricalBudgets(DEFAULT_USER_ACCOUNT.getId(), null, null);
        final List<HistoricalBudgetValueDto> firstValues = values.stream().filter(value -> value.getBudgetId() == first.getId()).toList();
        final List<HistoricalBudgetValueDto> secondValues = values.stream().filter(value -> value.getBudgetId() == second.getId()).toList();

        assertFalse(firstValues.isEmpty());
        assertEquals(firstValues.size(), secondValues.size());
        assertTrue(firstValues.stream().allMatch(value -> value.getBudgeted() == 250.0 && value.getGroupId() == TRANSACTION_GROUP_REGEX.getId()));
        assertTrue(secondValues.stream().allMatch(value -> value.getBudgeted() == 100.0));
        assertEquals(LocalDate.of(2025, 1, 1), firstValues.stream().map(HistoricalBudgetValueDto::getDate).min(LocalDate::compareTo).orElseThrow());

        budgetService.deleteBudget(DEFAULT_USER_ACCOUNT.getId(), first.getId());

        final List<HistoricalBudgetValueDto> remaining = budgetService.getHistoricalBudgets(DEFAULT_USER_ACCOUNT.getId(), null, null);
        assertEquals(secondValues.size(), remaining.size());
        assertTrue(remaining.stream().allMatch(value -> value.getBudgetId() == second.getId()));
    }

    @Test
    void testEndDateIsInclusiveAndNotExtended() {
        final CreateOrUpdateBudgetRequest request = request(null, TRANSACTION_GROUP_REGEX.getId(), 1200.0);
        request.setStartDate(LocalDate.of(2027, 7, 1));
        request.setEndDate(LocalDate.of(2027, 7, 31));
        budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request);

        final List<HistoricalBudgetValueDto> values = budgetService.getHistoricalBudgets(DEFAULT_USER_ACCOUNT.getId(), null, null);
        assertEquals(1, values.size());
        assertEquals(LocalDate.of(2027, 7, 1), values.getFirst().getDate());
    }

    @Test
    void testYearlyBudgetIsAnchoredOnStartDate() {
        final List<LocalDate> dates = datesOf(budget(DateRange.YEAR, LocalDate.of(2026, 12, 2), LocalDate.of(2029, 1, 1)));
        assertEquals(List.of(LocalDate.of(2026, 12, 2), LocalDate.of(2027, 12, 2), LocalDate.of(2028, 12, 2)), dates);
    }

    @Test
    void testMonthlyBudgetIsAnchoredOnStartDate() {
        final List<LocalDate> dates = datesOf(budget(DateRange.MONTH, LocalDate.of(2026, 12, 2), LocalDate.of(2027, 12, 1)));
        assertEquals(12, dates.size());
        assertTrue(dates.stream().allMatch(date -> date.getDayOfMonth() == 2));
        assertEquals(LocalDate.of(2026, 12, 2), dates.getFirst());
        assertEquals(LocalDate.of(2027, 11, 2), dates.getLast());
    }

    @Test
    void testMonthlyBudgetAtEndOfMonthDoesNotDrift() {
        final List<LocalDate> dates = datesOf(budget(DateRange.MONTH, LocalDate.of(2027, 1, 31), LocalDate.of(2027, 4, 29)));
        assertEquals(List.of(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31)), dates);
    }

    @Test
    void testWeeklyBudgetIsAnchoredOnStartDate() {
        // 2026-12-02 is a Wednesday
        final List<LocalDate> dates = datesOf(budget(DateRange.WEEK, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 30)));
        assertEquals(List.of(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 30)), dates);
    }

    @Test
    void testOnceBudgetHasSingleValue() {
        final List<LocalDate> dates = datesOf(budget(DateRange.ONCE, LocalDate.of(2026, 12, 2), null));
        assertEquals(List.of(LocalDate.of(2026, 12, 2)), dates);
    }

    @Test
    void testSpentIsSummedPerAnchoredPeriod() {
        groupedTransaction(LocalDate.of(2026, 12, 1), -10);   // before the budget starts
        groupedTransaction(LocalDate.of(2026, 12, 2), -20);   // first day of period 1
        groupedTransaction(LocalDate.of(2027, 1, 1), -30);    // still period 1
        groupedTransaction(LocalDate.of(2027, 1, 2), -40);    // first day of period 2

        final BudgetDto budget = budget(DateRange.MONTH, LocalDate.of(2026, 12, 2), LocalDate.of(2027, 2, 1));
        final List<HistoricalBudgetValueDto> values = budgetService.getHistoricalBudgets(DEFAULT_USER_ACCOUNT.getId(), null, null)
                .stream()
                .filter(value -> value.getBudgetId() == budget.getId())
                .sorted(java.util.Comparator.comparing(HistoricalBudgetValueDto::getDate))
                .toList();

        assertEquals(2, values.size());
        assertEquals(-50.0, values.get(0).getSpent(), 0.0001);
        assertEquals(-40.0, values.get(1).getSpent(), 0.0001);
    }

    private void groupedTransaction(final LocalDate date, final double amount) {
        final MoneyTransaction transaction = withExistingMoneyTransaction(DEFAULT_USER_ACCOUNT.getId(), DEFAULT_DEBIT_ACCOUNT.getId(),
                date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), CURRENCY_EURO_ID, amount, null, "", "");
        transaction.setGroupId(TRANSACTION_GROUP_REGEX.getId());
        transaction.setExchangeRate(1.0);
        moneyTransactionRepository.saveAndFlush(transaction);
    }

    private BudgetDto budget(final DateRange dateRange, final LocalDate startDate, final LocalDate endDate) {
        final CreateOrUpdateBudgetRequest request = request(null, TRANSACTION_GROUP_REGEX.getId(), 130.0);
        request.setDateRange(dateRange);
        request.setStartDate(startDate);
        request.setEndDate(endDate);
        return budgetService.createOrUpdateBudget(DEFAULT_USER_ACCOUNT.getId(), request);
    }

    private List<LocalDate> datesOf(final BudgetDto budget) {
        return budgetService.getHistoricalBudgets(DEFAULT_USER_ACCOUNT.getId(), null, null)
                .stream()
                .filter(value -> value.getBudgetId() == budget.getId())
                .map(HistoricalBudgetValueDto::getDate)
                .sorted()
                .toList();
    }

    private static CreateOrUpdateBudgetRequest request(final Long id, final long groupId, final double budgeted) {
        final CreateOrUpdateBudgetRequest request = new CreateOrUpdateBudgetRequest();
        request.setId(id);
        request.setName("Budget " + budgeted);
        request.setGroupId(groupId);
        request.setStartDate(LocalDate.of(2025, 1, 1));
        request.setDateRange(DateRange.MONTH);
        request.setDateRangeAmount(1);
        request.setBudgeted(budgeted);
        return request;
    }
}
