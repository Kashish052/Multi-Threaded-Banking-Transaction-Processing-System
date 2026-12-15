
package com.kashish.bank;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.kashish.bank.exception.AccountNotFoundException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;

@SpringBootTest
class AccountNotFoundIntegrationTest {

    private static final String EXISTING_ACCOUNT = "BENCH-CREDIT";

        @Autowired
        private TransactionProcessor processor;

    @Test
    void shouldRejectDepositToNonExistingAccount() {

        TransactionRequest request = new TransactionRequest(
                "MISSING-DEPOSIT-" + UUID.randomUUID(),
                null,
                "MISSING-DESTINATION",
                new BigDecimal("10.00"),
                TransactionType.DEPOSIT
        );

        assertThrows(
                AccountNotFoundException.class,
                () -> processor.process(request)
        );
    }

    @Test
    void shouldRejectWithdrawalFromNonExistingAccount() {

        TransactionRequest request = new TransactionRequest(
                "MISSING-WITHDRAWAL-" + UUID.randomUUID(),
                "MISSING-SOURCE",
                null,
                new BigDecimal("10.00"),
                TransactionType.WITHDRAWAL
        );

        assertThrows(
                AccountNotFoundException.class,
                () -> processor.process(request)
        );
    }

    @Test
    void shouldRejectTransferToNonExistingDestination() {

        TransactionRequest request = new TransactionRequest(
                "MISSING-TRANSFER-" + UUID.randomUUID(),
                EXISTING_ACCOUNT,
                "MISSING-DESTINATION",
                new BigDecimal("10.00"),
                TransactionType.TRANSFER
        );

        assertThrows(
                AccountNotFoundException.class,
                () -> processor.process(request)
        );
    }
}
