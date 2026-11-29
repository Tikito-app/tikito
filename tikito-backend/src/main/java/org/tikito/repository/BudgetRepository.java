package org.tikito.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.tikito.entity.money.Budget;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {
    List<Budget> findByUserId(long userId);

    Optional<Budget> findByUserIdAndId(long userId, long id);

    @Modifying
    void deleteByUserIdAndId(long userId, long id);

    @Modifying
    void deleteByUserIdAndGroupId(long userId, long groupId);
}
