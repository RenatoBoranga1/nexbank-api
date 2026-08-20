package com.renatoboranga.nexbank.account;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class AccountDtos {

    private AccountDtos() {
    }

    public record OpenRequest(@NotNull UUID customerId) {
    }

    public record Response(
            UUID id,
            String accountNumber,
            UUID customerId,
            BigDecimal balance,
            AccountStatus status,
            long version,
            Instant createdAt) {
        static Response from(Account account) {
            return new Response(
                    account.getId(),
                    account.getAccountNumber(),
                    account.getCustomer().getId(),
                    account.getBalance(),
                    account.getStatus(),
                    account.getVersion(),
                    account.getCreatedAt());
        }
    }
}
