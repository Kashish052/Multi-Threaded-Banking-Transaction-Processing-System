package com.kashish.bank.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.kashish.bank.exception.BankingException;
import com.kashish.bank.exception.DuplicateTransactionException;
import com.kashish.bank.exception.InvalidTransactionException;
import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionResult;
import com.kashish.bank.model.TransactionStatus;

@Service
public class TransactionProcessor {

    private static final Logger log =
            LoggerFactory.getLogger(TransactionProcessor.class);

    private final TransactionExecutionService executionService;
    private final FailurePersistenceService failurePersistenceService;

    public TransactionProcessor(
            TransactionExecutionService executionService,
            FailurePersistenceService failurePersistenceService) {

        this.executionService = executionService;
        this.failurePersistenceService = failurePersistenceService;
    }
    public TransactionResult process(TransactionRequest request)
            throws BankingException {

        long started = System.nanoTime();

        validateShape(request);

        try {
            TransactionResult result = executionService.execute(request);

            log.info(
                    "transactionId={} account={} thread={} operation={} result=SUCCESS durationMs={}",
                    request.transactionId(),
                    safeAccount(request),
                    Thread.currentThread().getName(),
                    request.type(),
                    elapsed(started));

            return result;

        } catch (BankingException exception) {

            TransactionStatus status =
                    exception instanceof DuplicateTransactionException
                            ? TransactionStatus.REJECTED
                            : TransactionStatus.FAILED;

            persistFailureSafely(request, status, exception.getMessage());

            log.warn(
                    "transactionId={} account={} thread={} operation={} errorCategory={} durationMs={}",
                    request.transactionId(),
                    safeAccount(request),
                    Thread.currentThread().getName(),
                    request.type(),
                    exception.getClass().getSimpleName(),
                    elapsed(started));

            throw exception;
        }
    }

    private void persistFailureSafely(
            TransactionRequest request,
            TransactionStatus status,
            String reason) {

        try {
            failurePersistenceService.persist(request, status, reason);

        } catch (RuntimeException exception) {

            log.error(
                    "Could not persist failure record: transactionId={}",
                    request.transactionId(),
                    exception);
        }
    }

    private void validateShape(TransactionRequest request)
            throws InvalidTransactionException {

        if (request == null
                || request.amount() == null
                || request.type() == null
                || request.transactionId() == null
                || request.transactionId().isBlank()) {

            throw new InvalidTransactionException(
                    "Transaction details are required");
        }

        if (request.amount().scale() > 2
                || request.amount().signum() <= 0) {

            throw new InvalidTransactionException(
                    "Amount must be positive and have at most two decimal places");
        }

        switch (request.type()) {

            case DEPOSIT -> {
                if (blank(request.destinationAccount())
                        || !blank(request.sourceAccount())) {

                    throw new InvalidTransactionException(
                            "Deposit requires destinationAccount only");
                }
            }

            case WITHDRAWAL -> {
                if (blank(request.sourceAccount())
                        || !blank(request.destinationAccount())) {

                    throw new InvalidTransactionException(
                            "Withdrawal requires sourceAccount only");
                }
            }

            case TRANSFER -> {
                if (blank(request.sourceAccount())
                        || blank(request.destinationAccount())
                        || request.sourceAccount().equals(
                                request.destinationAccount())) {

                    throw new InvalidTransactionException(
                            "Transfer requires two different accounts");
                }
            }
        }
    }

    private String safeAccount(TransactionRequest request) {

        return request.sourceAccount() != null
                ? request.sourceAccount()
                : request.destinationAccount();
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private long elapsed(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }
}