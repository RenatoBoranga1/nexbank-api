package com.renatoboranga.nexbank.transaction;

import com.renatoboranga.nexbank.shared.web.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1")
public class TransactionController {

    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    @PostMapping("/accounts/{accountId}/deposits")
    public TransactionDtos.Response deposit(
            @PathVariable UUID accountId,
            @Valid @RequestBody TransactionDtos.MoneyRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(min = 8, max = 128) String key) {
        return service.deposit(accountId, request.amount(), key);
    }

    @PostMapping("/accounts/{accountId}/withdrawals")
    public TransactionDtos.Response withdraw(
            @PathVariable UUID accountId,
            @Valid @RequestBody TransactionDtos.MoneyRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(min = 8, max = 128) String key) {
        return service.withdraw(accountId, request.amount(), key);
    }

    @PostMapping("/accounts/{accountId}/transfers")
    public TransactionDtos.Response transfer(
            @PathVariable UUID accountId,
            @Valid @RequestBody TransactionDtos.TransferRequest request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(min = 8, max = 128) String key) {
        return service.transfer(accountId, request.targetAccountId(), request.amount(), key);
    }

    @GetMapping("/transactions")
    public PageResponse<TransactionDtos.Response> list(Pageable pageable) {
        return service.list(pageable);
    }
}
