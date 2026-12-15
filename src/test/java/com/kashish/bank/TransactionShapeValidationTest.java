
package com.kashish.bank;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;


import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import com.kashish.bank.config.Database;
import com.kashish.bank.exception.InvalidTransactionException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;
import com.kashish.bank.service.TransactionProcessor;
@SpringBootTest
class TransactionShapeValidationTest {

        private static final String ACCOUNT = "BENCH-CREDIT";


            @Autowired
        private TransactionProcessor processor;

    private TransactionRequest createRequest(
            String source,
            String destination,
            TransactionType type) {

        return new TransactionRequest(
                "SHAPE-TEST-" + UUID.randomUUID(),
                source,
                destination,
                new BigDecimal("10.00"),
                type
        );
    }

    @Test
    void shouldRejectDepositWithoutDestinationAccount() {

        TransactionRequest request = createRequest(
                null, null, TransactionType.DEPOSIT);

        assertThrows(
                InvalidTransactionException.class,
                () -> processor.process(request)
        );
    }

    @Test
    void shouldRejectDepositWithSourceAccount() {

        TransactionRequest request = createRequest(
                ACCOUNT, "BENCH-RECEIVER", TransactionType.DEPOSIT);

        assertThrows(
                InvalidTransactionException.class,
                () -> processor.process(request)
        );
    }

    @Test
    void shouldRejectWithdrawalWithoutSourceAccount() {

        TransactionRequest request = createRequest(
                null, null, TransactionType.WITHDRAWAL);

        assertThrows(
                InvalidTransactionException.class,
                () -> processor.process(request)
        );
    }

    @Test
    void shouldRejectWithdrawalWithDestinationAccount() {

        TransactionRequest request = createRequest(
                ACCOUNT, "BENCH-RECEIVER", TransactionType.WITHDRAWAL);

        assertThrows(
                InvalidTransactionException.class,
                () -> processor.process(request)
        );
    }

    @Test
    void shouldRejectTransferWithoutDestinationAccount() {

        TransactionRequest request = createRequest(
                ACCOUNT, null, TransactionType.TRANSFER);

        assertThrows(
                InvalidTransactionException.class,
                () -> processor.process(request)
        );
    }

    @Test
    void shouldRejectTransferBetweenSameAccount() {

        TransactionRequest request = createRequest(
                ACCOUNT, ACCOUNT, TransactionType.TRANSFER);

        assertThrows(
                InvalidTransactionException.class,
                () -> processor.process(request)
        );
    }
}
