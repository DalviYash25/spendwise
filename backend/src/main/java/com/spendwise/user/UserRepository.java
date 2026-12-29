package com.spendwise.user;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByDemoTrueAndCreatedAtAfter(Instant cutoff);

    List<User> findByDemoTrueAndCreatedAtBefore(Instant cutoff);
}
