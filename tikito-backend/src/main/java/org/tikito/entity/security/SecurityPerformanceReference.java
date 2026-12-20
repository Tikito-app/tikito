package org.tikito.entity.security;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class SecurityPerformanceReference {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long securityId;

    public SecurityPerformanceReference(final Long securityId) {
        this.securityId = securityId;
    }
}
