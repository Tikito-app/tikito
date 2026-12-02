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
import org.tikito.dto.loan.LoanType;
import org.tikito.dto.money.PlannedBudgetValueDto;
import org.tikito.dto.money.PlannedBudgetValueKind;
import org.tikito.dto.money.PlannedBudgetValuePartDto;
import org.tikito.entity.loan.Loan;
import org.tikito.entity.loan.LoanValue;
import org.tikito.repository.LoanValueRepository;
import org.tikito.service.BaseIntegrationTest;
import org.tikito.service.LoanValueService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@ContextConfiguration(classes = TestcontainersConfiguration.class)
class PlannedBudgetServiceTest extends BaseIntegrationTest {

    @Autowired
    private PlannedBudgetService plannedBudgetService;

    @Autowired
    private BudgetService budgetService;

    @Autowired
    private LoanValueService loanValueService;

    @Autowired
    private LoanValueRepository loanValueRepository;

    @BeforeEach
    public void setup() {
        withDefaultCurrencies();
        withDefaultUserAccount();
        withDefaultAccounts();
        withDefaultMoneyTransactionGroups();
        loginWithDefaultUser();
    }

    @Test
    void testBudgetValuesHaveBudgetNameAndGroup() {
        final LocalDate start = LocalDate.now().withDayOfMonth(1);
        createBudget("Supermarket", start);

        final List<PlannedBudgetValueDto> values = plannedBudgetService.getPlannedValues(userId(), start, start.plusMonths(3));

        assertEquals(3, values.size());
        assertTrue(values.stream().allMatch(value -> value.getKind() == PlannedBudgetValueKind.BUDGET));
        assertTrue(values.stream().allMatch(value -> value.getName().equals("Supermarket")));
        assertTrue(values.stream().allMatch(value -> value.getGroupIds().equals(Set.of(TRANSACTION_GROUP_REGEX.getId()))));
        assertTrue(values.stream().allMatch(value -> value.getBudgeted() == -400.0));
        assertTrue(values.stream().allMatch(value -> value.getParts().isEmpty()));
    }

    @Test
    void testLoanValuesOnlyContainThePaymentsThatAreStillPlanned() {
        final Loan loan = loanStartedYearsAgo(2);
        final LocalDate today = LocalDate.now();

        final List<PlannedBudgetValueDto> values = plannedBudgetService.getPlannedValues(userId(), null, today.plusYears(1));
        final List<PlannedBudgetValueDto> loanValues = values.stream().filter(value -> value.getKind() == PlannedBudgetValueKind.LOAN).toList();

        // payments of the past are money transactions already, only what is still to be paid is planned
        assertFalse(loanValues.isEmpty());
        assertTrue(loanValues.stream().allMatch(value -> value.getDate().isAfter(today)), "a past period was planned: " + loanValues.getFirst().getDate());
        assertTrue(loanValues.stream().allMatch(value -> value.getSourceId() == loan.getId()));
        assertTrue(loanValues.stream().allMatch(value -> value.getName().equals("Mortgage")));
        assertTrue(loanValues.stream().allMatch(value -> value.getGroupIds().equals(Set.of(TRANSACTION_GROUP_REGEX.getId()))));
        assertTrue(loanValues.stream().allMatch(value -> value.getSpent() == 0));
    }

    @Test
    void testLoanPaymentIsRepaymentPlusInterestOfAllParts() {
        loanStartedYearsAgo(2);
        final LocalDate today = LocalDate.now();

        final List<PlannedBudgetValueDto> loanValues = plannedBudgetService.getPlannedValues(userId(), null, today.plusYears(1));
        final PlannedBudgetValueDto first = loanValues.stream().filter(value -> value.getKind() == PlannedBudgetValueKind.LOAN).findFirst().orElseThrow();

        final List<LoanValue> simulatedOnThatDate = loanValueRepository.findAll()
                .stream()
                .filter(value -> value.isSimulated() && value.getDate().equals(first.getDate()))
                .toList();
        final double expected = simulatedOnThatDate.stream().mapToDouble(value -> value.getLoanPaidThisPeriod() + value.getInterestPaidThisPeriod()).sum();

        assertEquals(2, first.getParts().size());
        assertEquals("Part 1", first.getParts().get(0).getName());
        assertEquals("Part 2", first.getParts().get(1).getName());
        assertTrue(first.getBudgeted() > 0, "planned loan payments are positive amounts, like expense budgets");
        assertEquals(expected, first.getBudgeted(), 0.0001);
        assertEquals(first.getBudgeted(), first.getParts().stream().mapToDouble(PlannedBudgetValuePartDto::getAmount).sum(), 0.0001);
    }

    @Test
    void testLoanPaymentsWithoutEndDateAreLimitedToTwoYears() {
        loanStartedYearsAgo(2);
        final LocalDate today = LocalDate.now();

        final List<PlannedBudgetValueDto> values = plannedBudgetService.getPlannedValues(userId(), null, null);

        assertFalse(values.isEmpty());
        assertTrue(values.stream().allMatch(value -> value.getDate().isBefore(today.plusYears(2))));
    }

    @Test
    void testValuesAreMergedAndSortedByDate() {
        loanStartedYearsAgo(2);
        final LocalDate start = LocalDate.now().withDayOfMonth(1);
        createBudget("Supermarket", start);

        final List<PlannedBudgetValueDto> values = plannedBudgetService.getPlannedValues(userId(), start, start.plusMonths(6));

        assertTrue(values.stream().anyMatch(value -> value.getKind() == PlannedBudgetValueKind.BUDGET));
        assertTrue(values.stream().anyMatch(value -> value.getKind() == PlannedBudgetValueKind.LOAN));
        for (int i = 1; i < values.size(); i++) {
            assertFalse(values.get(i).getDate().isBefore(values.get(i - 1).getDate()));
        }
    }

    @Test
    void testOtherUsersLoansAreNotIncluded() {
        loanStartedYearsAgo(2);

        assertTrue(plannedBudgetService.getPlannedValues(userId() + 1, null, null).isEmpty());
    }

    private long userId() {
        return DEFAULT_USER_ACCOUNT.getId();
    }

    private void createBudget(final String name, final LocalDate start) {
        final CreateOrUpdateBudgetRequest request = new CreateOrUpdateBudgetRequest();
        request.setName(name);
        request.setGroupId(TRANSACTION_GROUP_REGEX.getId());
        request.setBudgeted(-400.0);
        request.setDateRange(DateRange.MONTH);
        request.setDateRangeAmount(1);
        request.setStartDate(start);
        budgetService.createOrUpdateBudget(userId(), request);
    }

    /** A 30 year annuity loan with two parts, linked to a group, with no payments registered. */
    private Loan loanStartedYearsAgo(final int years) {
        final LocalDate start = LocalDate.now().minusYears(years).withDayOfMonth(1);
        final LocalDate end = start.plusYears(30);
        final Loan loan = withExistingLoan(DateRange.MONTH, "Mortgage", new ArrayList<>(List.of(
                loanPart("Part 1", 700_000, 0, start, end, LoanType.MORTGAGE_ANNUITEIT, new ArrayList<>(List.of(loanInterest(3.5, start, end)))),
                loanPart("Part 2", 400_000, 0, start, end, LoanType.MORTGAGE_ANNUITEIT, new ArrayList<>(List.of(loanInterest(3.0, start, end)))))));
        loan.getGroups().add(TRANSACTION_GROUP_REGEX);
        loanValueService.generateLoanValues(userId(), loan.getId());
        return loan;
    }
}
