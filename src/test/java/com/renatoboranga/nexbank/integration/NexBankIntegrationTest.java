package com.renatoboranga.nexbank.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.renatoboranga.nexbank.account.AccountDtos;
import com.renatoboranga.nexbank.account.AccountRepository;
import com.renatoboranga.nexbank.account.AccountService;
import com.renatoboranga.nexbank.audit.AuditRepository;
import com.renatoboranga.nexbank.auth.Role;
import com.renatoboranga.nexbank.auth.UserAccount;
import com.renatoboranga.nexbank.auth.UserAccountRepository;
import com.renatoboranga.nexbank.customer.CustomerDtos;
import com.renatoboranga.nexbank.customer.CustomerRepository;
import com.renatoboranga.nexbank.customer.CustomerService;
import com.renatoboranga.nexbank.shared.error.ConflictException;
import com.renatoboranga.nexbank.shared.error.InsufficientFundsException;
import com.renatoboranga.nexbank.shared.error.ResourceNotFoundException;
import com.renatoboranga.nexbank.transaction.TransactionDtos;
import com.renatoboranga.nexbank.transaction.TransactionRepository;
import com.renatoboranga.nexbank.transaction.TransactionService;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class NexBankIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))
                    .withDatabaseName("nexbank_test")
                    .withUsername("nexbank_test")
                    .withPassword("test-only-password");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("nexbank.security.jwt.secret", NexBankIntegrationTest::randomSecret);
    }

    @Autowired CustomerService customerService;
    @Autowired AccountService accountService;
    @Autowired TransactionService transactionService;
    @Autowired CustomerRepository customerRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired TransactionRepository transactionRepository;
    @Autowired AuditRepository auditRepository;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired MockMvc mockMvc;

    private ExecutorService executor;

    @BeforeEach
    void cleanDatabase() {
        auditRepository.deleteAll();
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        userAccountRepository.deleteAll();
        executor = Executors.newFixedThreadPool(2);
    }

    @AfterEach
    void shutdownExecutor() {
        executor.shutdownNow();
    }

    @Test
    void flywayCreatesVersionedSchema() {
        Integer tables = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN ('customers', 'accounts', 'transactions', 'audit_events', 'user_accounts')
                """, Integer.class);
        Integer migrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE", Integer.class);

        assertThat(tables).isEqualTo(5);
        assertThat(migrations).isEqualTo(5);
    }

    @Test
    void repeatedDepositWithSameKeyChangesBalanceOnlyOnce() {
        AccountDtos.Response account = account();
        String key = "deposit-" + UUID.randomUUID();

        TransactionDtos.Response first = transactionService.deposit(
                account.id(), new BigDecimal("25.10"), key);
        TransactionDtos.Response repeated = transactionService.deposit(
                account.id(), new BigDecimal("25.10"), key);

        assertThat(repeated.id()).isEqualTo(first.id());
        assertThat(accountService.find(account.id()).balance()).isEqualByComparingTo("25.10");
        assertThat(transactionRepository.count()).isEqualTo(1);
        assertThat(auditRepository.count()).isEqualTo(1);
    }

    @Test
    void reusedKeyWithDifferentPayloadIsRejected() {
        AccountDtos.Response account = account();
        String key = "deposit-" + UUID.randomUUID();
        transactionService.deposit(account.id(), new BigDecimal("10.00"), key);

        assertThatThrownBy(() -> transactionService.deposit(
                account.id(), new BigDecimal("11.00"), key))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Idempotency key");
    }

    @Test
    void concurrentRetriesWithSameKeyProduceOnePersistentEffect() throws Exception {
        AccountDtos.Response account = account();
        String key = "deposit-" + UUID.randomUUID();
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TransactionDtos.Response>> futures = new ArrayList<>();

        for (int index = 0; index < 2; index++) {
            futures.add(executor.submit(() -> {
                start.await();
                return transactionService.deposit(account.id(), new BigDecimal("15.00"), key);
            }));
        }
        start.countDown();

        TransactionDtos.Response first = futures.get(0).get();
        TransactionDtos.Response second = futures.get(1).get();
        assertThat(second.id()).isEqualTo(first.id());
        assertThat(accountService.find(account.id()).balance()).isEqualByComparingTo("15.00");
        assertThat(transactionRepository.count()).isEqualTo(1);
        assertThat(auditRepository.count()).isEqualTo(1);
    }

    @Test
    void transferIsAtomicAndConservesMoney() {
        AccountDtos.Response source = account();
        AccountDtos.Response target = account();
        transactionService.deposit(
                source.id(), new BigDecimal("100.00"), "deposit-" + UUID.randomUUID());

        transactionService.transfer(
                source.id(), target.id(), new BigDecimal("35.25"), "transfer-" + UUID.randomUUID());

        assertThat(accountService.find(source.id()).balance()).isEqualByComparingTo("64.75");
        assertThat(accountService.find(target.id()).balance()).isEqualByComparingTo("35.25");
        assertThat(transactionRepository.count()).isEqualTo(2);
        assertThat(auditRepository.count()).isEqualTo(2);
    }

    @Test
    void insufficientWithdrawalRollsBackWithoutTransaction() {
        AccountDtos.Response account = account();
        transactionService.deposit(
                account.id(), new BigDecimal("20.00"), "deposit-" + UUID.randomUUID());

        assertThatThrownBy(() -> transactionService.withdraw(
                account.id(), new BigDecimal("25.00"), "withdraw-" + UUID.randomUUID()))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(accountService.find(account.id()).balance()).isEqualByComparingTo("20.00");
        assertThat(transactionRepository.count()).isEqualTo(1);
    }

    @Test
    void failedTargetCreditRollsBackSourceDebitAndHistory() {
        AccountDtos.Response source = account();
        AccountDtos.Response target = account();
        transactionService.deposit(
                source.id(), new BigDecimal("50.00"), "deposit-" + UUID.randomUUID());
        jdbcTemplate.update("UPDATE accounts SET status = 'BLOCKED' WHERE id = ?", target.id());

        assertThatThrownBy(() -> transactionService.transfer(
                source.id(), target.id(), new BigDecimal("20.00"), "transfer-" + UUID.randomUUID()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not active");

        assertThat(accountService.find(source.id()).balance()).isEqualByComparingTo("50.00");
        assertThat(accountService.find(target.id()).balance()).isEqualByComparingTo("0.00");
        assertThat(transactionRepository.count()).isEqualTo(1);
        assertThat(auditRepository.count()).isEqualTo(1);
    }

    @Test
    void invalidMoneySelfTransferAndMissingAccountAreRejected() {
        AccountDtos.Response account = account();

        assertThatThrownBy(() -> transactionService.deposit(
                account.id(), BigDecimal.ZERO, "deposit-" + UUID.randomUUID()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("positive");
        assertThatThrownBy(() -> transactionService.deposit(
                account.id(), new BigDecimal("1.001"), "deposit-" + UUID.randomUUID()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("decimal places");
        assertThatThrownBy(() -> transactionService.transfer(
                account.id(), account.id(), BigDecimal.ONE, "transfer-" + UUID.randomUUID()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("must differ");
        assertThatThrownBy(() -> transactionService.withdraw(
                UUID.randomUUID(), BigDecimal.ONE, "withdraw-" + UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void concurrentWithdrawalsCannotOverdrawAccount() throws Exception {
        AccountDtos.Response account = account();
        transactionService.deposit(
                account.id(), new BigDecimal("100.00"), "deposit-" + UUID.randomUUID());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int index = 0; index < 2; index++) {
            String key = "withdraw-" + UUID.randomUUID();
            futures.add(executor.submit(() -> {
                start.await();
                transactionService.withdraw(account.id(), new BigDecimal("80.00"), key);
                return true;
            }));
        }
        start.countDown();

        int successful = 0;
        int insufficient = 0;
        for (Future<Boolean> future : futures) {
            try {
                if (future.get()) successful++;
            } catch (ExecutionException exception) {
                if (exception.getCause() instanceof InsufficientFundsException) insufficient++;
                else throw exception;
            }
        }

        assertThat(successful).isEqualTo(1);
        assertThat(insufficient).isEqualTo(1);
        assertThat(accountService.find(account.id()).balance()).isEqualByComparingTo("20.00");
        assertThat(transactionRepository.count()).isEqualTo(2);
    }

    @Test
    void securityEnforcesAnonymousUserAndAdminBoundaries() throws Exception {
        mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String userEmail = "user-" + UUID.randomUUID() + "@example.test";
        String userPassword = randomPassword();
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(userEmail, userPassword)))
                .andExpect(status().isCreated());
        UserAccount storedUser = userAccountRepository.findByEmailIgnoreCase(userEmail).orElseThrow();
        assertThat(storedUser.getPasswordHash()).isNotEqualTo(userPassword);
        assertThat(passwordEncoder.matches(userPassword, storedUser.getPasswordHash())).isTrue();
        String userToken = login(userEmail, userPassword);
        mockMvc.perform(get("/api/v1/customers").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customerJson()))
                .andExpect(status().isForbidden());

        String adminEmail = "admin-" + UUID.randomUUID() + "@example.test";
        String adminPassword = randomPassword();
        userAccountRepository.save(new UserAccount(
                adminEmail, passwordEncoder.encode(adminPassword), Role.ADMIN));
        String adminToken = login(adminEmail, adminPassword);
        mockMvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customerJson()))
                .andExpect(status().isCreated());
    }

    private AccountDtos.Response account() {
        CustomerDtos.Response customer = customerService.create(new CustomerDtos.CreateRequest(
                "Synthetic Customer", "customer-" + UUID.randomUUID() + "@example.test"));
        return accountService.open(new AccountDtos.OpenRequest(customer.id()));
    }

    private String login(String email, String password) throws Exception {
        String json = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(authJson(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.accessToken");
    }

    private String authJson(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private String customerJson() {
        return "{\"fullName\":\"Synthetic Customer\",\"email\":\"customer-"
                + UUID.randomUUID() + "@example.test\"}";
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String randomPassword() {
        return "Aa1!" + UUID.randomUUID();
    }
}
