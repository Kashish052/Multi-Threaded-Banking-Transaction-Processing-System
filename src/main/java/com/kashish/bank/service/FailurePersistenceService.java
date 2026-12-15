package com.kashish.bank.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.kashish.bank.model.TransactionRequest;
import com.kashish.bank.model.TransactionStatus;

@Service
public class FailurePersistenceService {

    private static final Logger log =
            LoggerFactory.getLogger(FailurePersistenceService.class);

    private final DataSource dataSource;

    public FailurePersistenceService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class)
    public void persist(
            TransactionRequest request,
            TransactionStatus status,
            String reason) {

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try {
            if (status != TransactionStatus.REJECTED) {
                insertFailure(connection, request, status, reason);
            }

            insertAudit(connection, request, status, reason);

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Could not persist failed transaction: "
                            + request.transactionId(),
                    exception);

        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private void insertFailure(
            Connection connection,
            TransactionRequest request,
            TransactionStatus status,
            String reason) throws SQLException {

        String sql =
                "INSERT INTO failed_transaction " +
                "(transaction_id, transaction_type, source_account, " +
                "destination_account, amount, status, failure_reason) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, request.transactionId());
            ps.setString(2, request.type().name());
            ps.setString(3, request.sourceAccount());
            ps.setString(4, request.destinationAccount());
            ps.setBigDecimal(5, request.amount());
            ps.setString(6, status.name());
            ps.setString(7, reason);

            try {
                ps.executeUpdate();

            } catch (SQLException exception) {

                // An existing failure record should not be inserted again.
                if (exception.getErrorCode() != 1062) {
                    throw exception;
                }

                log.warn(
                        "Failure record already exists: transactionId={}",
                        request.transactionId());
            }
        }
    }

    private void insertAudit(
            Connection connection,
            TransactionRequest request,
            TransactionStatus status,
            String reason) throws SQLException {

        String sql =
                "INSERT INTO transaction_audit " +
                "(transaction_id, transaction_type, status, reason, thread_name) " +
                "VALUES (?, ?, ?, ?, ?)";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, request.transactionId());
            ps.setString(2, request.type().name());
            ps.setString(3, status.name());
            ps.setString(4, reason);
            ps.setString(5, Thread.currentThread().getName());

            ps.executeUpdate();
        }
    }
}