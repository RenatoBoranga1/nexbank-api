package com.renatoboranga.nexbank.transaction;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<TransactionRecord, UUID> {

    Optional<TransactionRecord> findByIdempotencyKey(String idempotencyKey);

    @Query(value = """
            WITH acquired AS MATERIALIZED (
                SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))
            )
            SELECT hashtextextended(:key, 0) FROM acquired
            """, nativeQuery = true)
    long lockIdempotencyKey(@Param("key") String key);
}
