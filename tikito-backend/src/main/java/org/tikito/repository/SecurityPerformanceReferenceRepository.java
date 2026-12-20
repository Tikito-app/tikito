package org.tikito.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.tikito.entity.security.SecurityPerformanceReference;

public interface SecurityPerformanceReferenceRepository extends JpaRepository<SecurityPerformanceReference, Long> {
    boolean existsBySecurityId(Long securityId);
}
