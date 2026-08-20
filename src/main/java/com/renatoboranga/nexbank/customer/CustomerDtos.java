package com.renatoboranga.nexbank.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record CreateRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 254) String email) {
    }

    public record Response(UUID id, String fullName, String email, Instant createdAt) {
        static Response from(Customer customer) {
            return new Response(
                    customer.getId(),
                    customer.getFullName(),
                    customer.getEmail(),
                    customer.getCreatedAt());
        }
    }
}
