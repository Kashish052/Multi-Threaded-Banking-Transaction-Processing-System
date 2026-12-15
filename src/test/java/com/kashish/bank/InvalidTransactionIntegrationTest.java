
package com.kashish.bank;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionType;

class InvalidTransactionIntegrationTest {

    private static final String ACCOUNT = "BENCH-CREDIT";

    @Test
    void shouldRejectZeroAmountDeposit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TransactionRequest(
                        "INVALID-ZERO-" + UUID.randomUUID(),
                        null,
                        ACCOUNT,
                        BigDecimal.ZERO,
                        TransactionType.DEPOSIT
                )
        );
    }

    @Test
    void shouldRejectNegativeAmountDeposit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TransactionRequest(
                        "INVALID-NEGATIVE-" + UUID.randomUUID(),
                        null,
                        ACCOUNT,
                        new BigDecimal("-50.00"),
                        TransactionType.DEPOSIT
                )
        );
    }

    @Test
    void shouldRejectAmountWithMoreThanTwoDecimalPlaces() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new TransactionRequest(
                        "INVALID-PRECISION-" + UUID.randomUUID(),
                        null,
                        ACCOUNT,
                        new BigDecimal("10.123"),
                        TransactionType.DEPOSIT
                )
        );
    }

    @Test
    void shouldRejectNullTransactionType() {

        assertThrows(
                NullPointerException.class,
                () -> new TransactionRequest(
                        "INVALID-TYPE-" + UUID.randomUUID(),
                        null,
                        ACCOUNT,
                        new BigDecimal("10.00"),
                        null
                )
        );
    }
    @Test
void shouldRejectNullTransactionId() {

    assertThrows(
            NullPointerException.class,
            () -> new TransactionRequest(
                    null,
                    null,
                    ACCOUNT,
                    new BigDecimal("10.00"),
                    TransactionType.DEPOSIT
            )
    );
}

@Test
void shouldRejectBlankTransactionId() {

    assertThrows(
            IllegalArgumentException.class,
            () -> new TransactionRequest(
                    "   ",
                    null,
                    ACCOUNT,
                    new BigDecimal("10.00"),
                    TransactionType.DEPOSIT
            )
    );
}
}
