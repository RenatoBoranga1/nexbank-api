package com.renatoboranga.nexbank.account;

import com.renatoboranga.nexbank.customer.Customer;
import com.renatoboranga.nexbank.shared.error.ConflictException;
import com.renatoboranga.nexbank.shared.error.InsufficientFundsException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private UUID id;

    @Column(name = "account_number", nullable = false, length = 24)
    private String accountNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AccountStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Account() {
    }

    public Account(Customer customer) {
        this.id = UUID.randomUUID();
        this.accountNumber = "NX" + UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase();
        this.customer = customer;
        this.balance = new BigDecimal("0.00");
        this.status = AccountStatus.ACTIVE;
        this.createdAt = Instant.now();
    }

    public void credit(BigDecimal amount) {
        assertActive();
        balance = balance.add(amount);
    }

    public void debit(BigDecimal amount) {
        assertActive();
        if (balance.compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient account balance");
        }
        balance = balance.subtract(amount);
    }

    private void assertActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new ConflictException("Account is not active");
        }
    }

    public UUID getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public Customer getCustomer() { return customer; }
    public BigDecimal getBalance() { return balance; }
    public AccountStatus getStatus() { return status; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
}
