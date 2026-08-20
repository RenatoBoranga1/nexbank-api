package com.renatoboranga.nexbank.transaction;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class TransactionDtos {

    private TransactionDtos() {
    }

    public record MoneyRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount) {
    }

    public record TransferRequest(
            @NotNull UUID targetAccountId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount) {
    }

    public record Response(
            UUID id,
            TransactionType type,
            BigDecimal amount,
            UUID sourceAccountId,
            UUID targetAccountId,
            Instant createdAt) {
        static Response from(TransactionRecord record) {
            return new Response(
                    record.getId(),
                    record.getType(),
                    record.getAmount(),
                    record.getSourceAccount() == null ? null : record.getSourceAccount().getId(),
                    record.getTargetAccount() == null ? null : record.getTargetAccount().getId(),
                    record.getCreatedAt());
        }
    }
}
