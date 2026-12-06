package com.finledger.integration;

import com.finledger.dto.request.CreateAccountRequest;
import com.finledger.dto.request.DepositRequest;
import com.finledger.dto.request.TransferRequest;
import com.finledger.dto.response.AccountResponse;
import com.finledger.dto.response.BalanceResponse;
import com.finledger.dto.response.TransactionResponse;
import com.finledger.domain.entity.User;
import com.finledger.domain.enums.AccountType;
import com.finledger.domain.enums.Role;
import com.finledger.repository.UserRepository;
import com.finledger.service.AccountService;
import com.finledger.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * THIS IS THE TEST TO RUN IN AN INTERVIEW DEMO.
 *
 * It spins up REAL PostgreSQL, Kafka, and Redis containers (Testcontainers),
 * then proves the two central claims of this project:
 *
 *  1. concurrentTransfersFromSameAccount_neverOverdraw() - fires many
 *     simultaneous transfer requests against one account with just enough
 *     balance for ONE of them to succeed, and asserts the account never
 *     goes negative and the final balance is mathematically exact. A naive
 *     "read balance, check, write balance" implementation FAILS this test.
 *
 *  2. retryingSameIdempotencyKey_neverDoubleCharges() - sends the identical
 *     transfer request twice with the same Idempotency-Key and asserts the
 *     money moves exactly once.
 *
 * Run with: mvn test -Dtest=FinLedgerConcurrencyIntegrationTest
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class FinLedgerConcurrencyIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("finledger_test")
            .withUsername("test")
            .withPassword("test");

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.0"));

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired private AccountService accountService;
    @Autowired private TransactionService transactionService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Long userAId;
    private Long userBId;
    private Long accountAId;
    private Long accountBId;

    @BeforeEach
    void setUp() {
        User userA = userRepository.save(User.builder()
                .name("Alice").email("alice+" + System.nanoTime() + "@test.com")
                .passwordHash(passwordEncoder.encode("Password@123")).role(Role.ROLE_USER).build());
        User userB = userRepository.save(User.builder()
                .name("Bob").email("bob+" + System.nanoTime() + "@test.com")
                .passwordHash(passwordEncoder.encode("Password@123")).role(Role.ROLE_USER).build());
        userAId = userA.getId();
        userBId = userB.getId();

        AccountResponse accountA = accountService.createAccount(userAId, new CreateAccountRequest(AccountType.WALLET, "USD"));
        AccountResponse accountB = accountService.createAccount(userBId, new CreateAccountRequest(AccountType.WALLET, "USD"));
        accountAId = accountA.id();
        accountBId = accountB.id();

        // Fund account A with exactly 100.00 - enough for ONE 100.00 transfer, not two.
        transactionService.deposit(userAId, new DepositRequest(accountAId, new BigDecimal("100.00")), "seed-deposit-" + accountAId);
    }

    @Test
    void concurrentTransfersFromSameAccount_neverOverdraw() throws InterruptedException {
        int attempts = 10;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<TransactionResponse>> futures = new java.util.ArrayList<>();

        // Fire 10 concurrent requests, each trying to transfer the FULL 100.00
        // balance out of account A to account B. Only one can possibly succeed;
        // the other 9 must be correctly rejected as insufficient balance.
        for (int i = 0; i < attempts; i++) {
            int attemptNum = i;
            futures.add(pool.submit(() -> {
                startGate.await();
                return transactionService.transfer(
                        userAId,
                        new TransferRequest(accountAId, accountBId, new BigDecimal("100.00")),
                        "concurrent-attempt-" + attemptNum);
            }));
        }

        startGate.countDown(); // release all threads at once

        int succeeded = 0;
        int rejected = 0;
        for (Future<TransactionResponse> future : futures) {
            try {
                future.get(30, TimeUnit.SECONDS);
                succeeded++;
            } catch (ExecutionException | TimeoutException e) {
                rejected++;
            }
        }
        pool.shutdown();

        // Exactly one transfer should have succeeded - this is the core assertion.
        assertThat(succeeded).isEqualTo(1);
        assertThat(rejected).isEqualTo(attempts - 1);

        BalanceResponse finalBalanceA = accountService.getBalance(accountAId, userAId, false);
        BalanceResponse finalBalanceB = accountService.getBalance(accountBId, userBId, false);

        // The account must NEVER go negative, and the money must have moved
        // exactly once - not been duplicated or lost.
        assertThat(finalBalanceA.availableBalance()).isEqualByComparingTo("0.00");
        assertThat(finalBalanceB.availableBalance()).isEqualByComparingTo("100.00");
    }

    @Test
    void retryingSameIdempotencyKey_neverDoubleCharges() {
        String sharedKey = "retry-demo-key-001";
        TransferRequest request = new TransferRequest(accountAId, accountBId, new BigDecimal("40.00"));

        TransactionResponse first = transactionService.transfer(userAId, request, sharedKey);
        // Simulate the client's network timing out and retrying with the SAME key.
        TransactionResponse retry = transactionService.transfer(userAId, request, sharedKey);

        assertThat(first.id()).isEqualTo(retry.id());

        BalanceResponse balanceA = accountService.getBalance(accountAId, userAId, false);
        BalanceResponse balanceB = accountService.getBalance(accountBId, userBId, false);

        // Only ONE 40.00 transfer should have happened, not two.
        assertThat(balanceA.availableBalance()).isEqualByComparingTo("60.00");
        assertThat(balanceB.availableBalance()).isEqualByComparingTo("40.00");
    }
}
