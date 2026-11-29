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
import org.tikito.service.BaseIntegrationTest;

import java.time.LocalDate;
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
