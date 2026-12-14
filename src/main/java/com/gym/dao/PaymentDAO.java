package com.gym.dao;

import com.gym.config.DatabaseConfig;
import com.gym.model.Payment;
import com.gym.model.Person;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Ödemeler / Kasa tablosu için saf JDBC veri erişim sınıfı.
 */
@Repository
public class PaymentDAO {

    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS payments (
                id BIGINT AUTO_INCREMENT PRIMARY KEY,
                member_id BIGINT NULL,
                member_name VARCHAR(160) NOT NULL,
                package_name VARCHAR(160) NOT NULL,
                membership_months INT NOT NULL DEFAULT 1,
                campaign_code VARCHAR(40) NOT NULL DEFAULT 'STANDARD',
                transaction_type VARCHAR(30) NOT NULL DEFAULT 'NEW_REGISTRATION',
                amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                payment_method VARCHAR(20) NOT NULL DEFAULT 'CASH',
                card_holder_name VARCHAR(120) NULL,
                card_last4 VARCHAR(4) NULL,
                created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                CONSTRAINT fk_payments_member FOREIGN KEY (member_id)
                    REFERENCES members(id) ON DELETE SET NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
            """;

    private final DatabaseConfig databaseConfig;

    public PaymentDAO(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    private void ensureTableExists(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(CREATE_TABLE_SQL);
        }
    }

    public record PaymentSummary(
            double totalRevenue,
            double cashTotal,
            double cardTotal,
            int totalCount,
            int cashCount,
            int cardCount
    ) {}

    public Payment save(Payment payment) throws SQLException {
        String sql = """
                INSERT INTO payments
                (member_id, member_name, package_name, membership_months, campaign_code,
                 transaction_type, amount, payment_method, card_holder_name, card_last4, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        LocalDateTime now = payment.getCreatedAt() != null
                ? payment.getCreatedAt()
                : LocalDateTime.now(Person.SYSTEM_ZONE);
        payment.setCreatedAt(now);

        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                if (payment.getMemberId() != null) {
                    ps.setLong(1, payment.getMemberId());
                } else {
                    ps.setNull(1, Types.BIGINT);
                }
                ps.setString(2, payment.getMemberName());
                ps.setString(3, payment.getPackageName());
                ps.setInt(4, payment.getMembershipMonths());
                ps.setString(5, payment.getCampaignCode() != null ? payment.getCampaignCode() : "STANDARD");
                ps.setString(6, payment.getTransactionType() != null ? payment.getTransactionType() : "NEW_REGISTRATION");
                ps.setDouble(7, payment.getAmount());
                ps.setString(8, payment.getPaymentMethod() != null ? payment.getPaymentMethod() : "CASH");
                if (payment.getCardHolderName() != null && !payment.getCardHolderName().isBlank()) {
                    ps.setString(9, payment.getCardHolderName().trim());
                } else {
                    ps.setNull(9, Types.VARCHAR);
                }
                if (payment.getCardLast4() != null && !payment.getCardLast4().isBlank()) {
                    ps.setString(10, payment.getCardLast4().trim());
                } else {
                    ps.setNull(10, Types.VARCHAR);
                }
                ps.setTimestamp(11, Timestamp.valueOf(now));
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        payment.setId(keys.getLong(1));
                    }
                }
            }
        }
        return payment;
    }

    public List<Payment> findAll(String paymentMethod) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT id, member_id, member_name, package_name, membership_months, campaign_code,
                       transaction_type, amount, payment_method, card_holder_name, card_last4, created_at
                FROM payments
                """);
        boolean filterMethod = paymentMethod != null && !paymentMethod.isBlank() && !"ALL".equalsIgnoreCase(paymentMethod);
        if (filterMethod) {
            sql.append(" WHERE payment_method = ? ");
        }
        sql.append(" ORDER BY created_at DESC, id DESC");

        List<Payment> list = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                if (filterMethod) {
                    ps.setString(1, paymentMethod.trim().toUpperCase());
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapRow(rs));
                    }
                }
            }
        }
        return list;
    }

    public boolean deleteById(Long id) throws SQLException {
        String sql = "DELETE FROM payments WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, id);
                return ps.executeUpdate() > 0;
            }
        }
    }

    public PaymentSummary getSummary() throws SQLException {
        String sql = """
                SELECT
                    COALESCE(SUM(amount), 0) AS total_revenue,
                    COALESCE(SUM(CASE WHEN payment_method = 'CASH' THEN amount ELSE 0 END), 0) AS cash_total,
                    COALESCE(SUM(CASE WHEN payment_method = 'CARD' THEN amount ELSE 0 END), 0) AS card_total,
                    COUNT(*) AS total_count,
                    SUM(CASE WHEN payment_method = 'CASH' THEN 1 ELSE 0 END) AS cash_count,
                    SUM(CASE WHEN payment_method = 'CARD' THEN 1 ELSE 0 END) AS card_count
                FROM payments
                """;
        try (Connection conn = databaseConfig.getConnection()) {
            ensureTableExists(conn);
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new PaymentSummary(
                            rs.getDouble("total_revenue"),
                            rs.getDouble("cash_total"),
                            rs.getDouble("card_total"),
                            rs.getInt("total_count"),
                            rs.getInt("cash_count"),
                            rs.getInt("card_count")
                    );
                }
            }
        }
        return new PaymentSummary(0, 0, 0, 0, 0, 0);
    }

    private Payment mapRow(ResultSet rs) throws SQLException {
        Payment p = new Payment();
        p.setId(rs.getLong("id"));
        long memberId = rs.getLong("member_id");
        if (!rs.wasNull()) {
            p.setMemberId(memberId);
        }
        p.setMemberName(rs.getString("member_name"));
        p.setPackageName(rs.getString("package_name"));
        p.setMembershipMonths(rs.getInt("membership_months"));
        p.setCampaignCode(rs.getString("campaign_code"));
        p.setTransactionType(rs.getString("transaction_type"));
        p.setAmount(rs.getDouble("amount"));
        p.setPaymentMethod(rs.getString("payment_method"));
        p.setCardHolderName(rs.getString("card_holder_name"));
        p.setCardLast4(rs.getString("card_last4"));
        Timestamp ts = rs.getTimestamp("created_at");
        if (ts != null) {
            p.setCreatedAt(ts.toLocalDateTime());
        }
        return p;
    }
}
