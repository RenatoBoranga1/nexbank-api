package com.renatoboranga.nexbank.transaction;

import com.renatoboranga.nexbank.account.Account;
import com.renatoboranga.nexbank.account.AccountRepository;
import com.renatoboranga.nexbank.audit.AuditService;
import com.renatoboranga.nexbank.shared.error.ConflictException;
import com.renatoboranga.nexbank.shared.error.ResourceNotFoundException;
import com.renatoboranga.nexbank.shared.web.PageResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionService {

    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final AuditService auditService;

    public TransactionService(
            AccountRepository accounts,
            TransactionRepository transactions,
            AuditService auditService) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.auditService = auditService;
    }

    @Transactional
    public TransactionDtos.Response deposit(UUID accountId, BigDecimal rawAmount, String key) {
        BigDecimal amount = money(rawAmount);
        String fingerprint = fingerprint("DEPOSIT", accountId, null, amount);
        transactions.lockIdempotencyKey(key);
        TransactionDtos.Response previous = previous(key, fingerprint);
        if (previous != null) return previous;
        Account target = lock(accountId);
        target.credit(amount);
        return save(TransactionType.DEPOSIT, amount, null, target, key, fingerprint);
    }

    @Transactional
    public TransactionDtos.Response withdraw(UUID accountId, BigDecimal rawAmount, String key) {
        BigDecimal amount = money(rawAmount);
        String fingerprint = fingerprint("WITHDRAWAL", accountId, null, amount);
        transactions.lockIdempotencyKey(key);
        TransactionDtos.Response previous = previous(key, fingerprint);
        if (previous != null) return previous;
        Account source = lock(accountId);
        source.debit(amount);
        return save(TransactionType.WITHDRAWAL, amount, source, null, key, fingerprint);
    }

    @Transactional
    public TransactionDtos.Response transfer(
            UUID sourceId, UUID targetId, BigDecimal rawAmount, String key) {
        if (sourceId.equals(targetId)) {
            throw new ConflictException("Source and target accounts must differ");
        }
        BigDecimal amount = money(rawAmount);
        String fingerprint = fingerprint("TRANSFER", sourceId, targetId, amount);
        transactions.lockIdempotencyKey(key);
        TransactionDtos.Response previous = previous(key, fingerprint);
        if (previous != null) return previous;

        UUID firstId = sourceId.compareTo(targetId) < 0 ? sourceId : targetId;
        UUID secondId = sourceId.compareTo(targetId) < 0 ? targetId : sourceId;
        Account first = lock(firstId);
        Account second = lock(secondId);
        Account source = first.getId().equals(sourceId) ? first : second;
        Account target = first.getId().equals(targetId) ? first : second;

        source.debit(amount);
        target.credit(amount);
        return save(TransactionType.TRANSFER, amount, source, target, key, fingerprint);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionDtos.Response> list(Pageable pageable) {
        return PageResponse.from(transactions.findAll(pageable).map(TransactionDtos.Response::from));
    }

    private TransactionDtos.Response save(
            TransactionType type,
            BigDecimal amount,
            Account source,
            Account target,
            String key,
            String fingerprint) {
        TransactionRecord saved = transactions.saveAndFlush(
                new TransactionRecord(type, amount, source, target, key, fingerprint));
        auditService.record(type.name(), "transaction", saved.getId().toString());
        return TransactionDtos.Response.from(saved);
    }

    private TransactionDtos.Response previous(String key, String fingerprint) {
        return transactions.findByIdempotencyKey(key).map(existing -> {
            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new ConflictException("Idempotency key was already used for another request");
            }
            return TransactionDtos.Response.from(existing);
        }).orElse(null);
    }

    private Account lock(UUID id) {
        return accounts.findLockedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }

    private BigDecimal money(BigDecimal amount) {
        try {
            BigDecimal normalized = amount.setScale(2, RoundingMode.UNNECESSARY);
            if (normalized.signum() <= 0) {
                throw new ConflictException("Amount must be positive");
            }
            return normalized;
        } catch (ArithmeticException exception) {
            throw new ConflictException("Amount must have at most two decimal places");
        }
    }

    private String fingerprint(String operation, UUID source, UUID target, BigDecimal amount) {
        String value = operation + '|' + source + '|' + target + '|' + amount.toPlainString();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
