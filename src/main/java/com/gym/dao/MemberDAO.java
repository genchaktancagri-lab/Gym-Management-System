package com.gym.dao;

import com.gym.config.DatabaseConfig;
import com.gym.model.Member;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Üye tablosu için saf JDBC veri erişim sınıfı.
 */
@Repository
public class MemberDAO implements GenericRepository<Member> {

    private final DatabaseConfig databaseConfig;

    public MemberDAO(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    private static final String BASE_SELECT = """
            SELECT m.id, m.first_name, m.last_name, m.gender, m.birth_date, m.phone,
                   m.height_cm, m.weight_kg, m.membership_months, m.bonus_months,
                   m.campaign_code, m.campaign_name, m.base_price, m.discount_amount, m.final_price,
                   m.last_payment_method,
                   m.registration_date, m.expiration_date, m.membership_status,
                   m.trainer_id, m.trainer_preference,
                   m.program_id, m.bmi, m.bmi_category, m.photo_data, m.trainer_note, m.custom_program_json, m.created_at,
                   CONCAT(t.first_name, ' ', t.last_name) AS trainer_name,
                   t.gender AS trainer_gender,
                   p.name AS program_name
            FROM members m
            LEFT JOIN trainers t ON m.trainer_id = t.id
            LEFT JOIN workout_programs p ON m.program_id = p.id
            """;

    @Override
    public List<Member> findAll() throws SQLException {
        return findByFilter(null, null);
    }

    public List<Member> findByFilter(String gender, String search) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SELECT);
        List<Object> params = new ArrayList<>();
        List<String> conditions = new ArrayList<>();

        if (gender != null && !gender.isBlank() && !"ALL".equalsIgnoreCase(gender)) {
            conditions.add("m.gender = ?");
            params.add(gender.trim().toUpperCase());
        }

        if (search != null && !search.isBlank()) {
            conditions.add("(LOWER(CONCAT(m.first_name, ' ', m.last_name)) LIKE ? OR m.phone LIKE ? OR LOWER(CONCAT(COALESCE(t.first_name, ''), ' ', COALESCE(t.last_name, ''))) LIKE ?)");
            String like = "%" + search.trim().toLowerCase() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }

        if (!conditions.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", conditions));
        }
        sql.append(" ORDER BY m.created_at DESC, m.id DESC");

        List<Member> members = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    members.add(mapRow(rs));
                }
            }
        }
        return members;
    }

    public List<Member> findByTrainerId(Long trainerId) throws SQLException {
        String sql = BASE_SELECT + " WHERE m.trainer_id = ? ORDER BY m.created_at DESC, m.id DESC";
        List<Member> members = new ArrayList<>();
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, trainerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    members.add(mapRow(rs));
                }
            }
        }
        return members;
    }

    @Override
    public Optional<Member> findById(Long id) throws SQLException {
        String sql = BASE_SELECT + " WHERE m.id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public Member save(Member member) throws SQLException {
        return saveWithPasswordHash(member, null);
    }

    public Member saveWithPasswordHash(Member member, String passwordHash) throws SQLException {
        String sql = """
                INSERT INTO members
                (first_name, last_name, gender, birth_date, phone, height_cm, weight_kg,
                 membership_months, bonus_months, campaign_code, campaign_name,
                 base_price, discount_amount, final_price, last_payment_method,
                 registration_date, expiration_date, membership_status,
                 trainer_id, trainer_preference, program_id, bmi, bmi_category, photo_data, password_hash)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindMemberParams(ps, member);
            ps.setString(25, passwordHash);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    member.setId(keys.getLong(1));
                }
            }
        }
        return findById(member.getId()).orElse(member);
    }

    public void updatePasswordHash(Long memberId, String passwordHash) throws SQLException {
        String sql = "UPDATE members SET password_hash = ? WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setLong(2, memberId);
            ps.executeUpdate();
        }
    }

    public Member updateMeasurementsAndNote(Long memberId, double heightCm, double weightKg,
                                            double bmi, String bmiCategory, Long programId, String trainerNote) throws SQLException {
        String sql = """
                UPDATE members
                SET height_cm = ?, weight_kg = ?, bmi = ?, bmi_category = ?, program_id = ?, trainer_note = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDouble(1, heightCm);
            ps.setDouble(2, weightKg);
            ps.setDouble(3, bmi);
            ps.setString(4, bmiCategory);
            if (programId != null) {
                ps.setLong(5, programId);
            } else {
                ps.setNull(5, Types.BIGINT);
            }
            if (trainerNote != null && !trainerNote.isBlank()) {
                ps.setString(6, trainerNote.trim());
            } else {
                ps.setNull(6, Types.LONGVARCHAR);
            }
            ps.setLong(7, memberId);
            ps.executeUpdate();
        }
        return findById(memberId).orElseThrow();
    }

    public Member updateTrainer(Long memberId, Long trainerId) throws SQLException {
        String sql = "UPDATE members SET trainer_id = ? WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (trainerId != null) {
                ps.setLong(1, trainerId);
            } else {
                ps.setNull(1, Types.BIGINT);
            }
            ps.setLong(2, memberId);
            ps.executeUpdate();
        }
        return findById(memberId).orElseThrow();
    }

    public Member updateCustomProgram(Long memberId, String customProgramJson) throws SQLException {
        String sql = "UPDATE members SET custom_program_json = ? WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (customProgramJson != null && !customProgramJson.isBlank()) {
                ps.setString(1, customProgramJson);
            } else {
                ps.setNull(1, Types.LONGVARCHAR);
            }
            ps.setLong(2, memberId);
            ps.executeUpdate();
        }
        return findById(memberId).orElseThrow();
    }

    public Member updateOwnProfile(Long memberId, String phone, double heightCm, double weightKg,
                                   double bmi, String bmiCategory, Long programId, String photoData) throws SQLException {
        String sql = """
                UPDATE members
                SET phone = ?, height_cm = ?, weight_kg = ?, bmi = ?, bmi_category = ?, program_id = ?, photo_data = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, phone);
            ps.setDouble(2, heightCm);
            ps.setDouble(3, weightKg);
            ps.setDouble(4, bmi);
            ps.setString(5, bmiCategory);
            if (programId != null) {
                ps.setLong(6, programId);
            } else {
                ps.setNull(6, Types.BIGINT);
            }
            if (photoData != null && !photoData.isBlank()) {
                ps.setString(7, photoData);
            } else {
                ps.setNull(7, Types.LONGVARCHAR);
            }
            ps.setLong(8, memberId);
            ps.executeUpdate();
        }
        return findById(memberId).orElseThrow();
    }

    public Member updatePackage(Member member) throws SQLException {
        String sql = """
                UPDATE members
                SET membership_months = ?, bonus_months = ?, campaign_code = ?, campaign_name = ?,
                    base_price = ?, discount_amount = ?, final_price = ?, last_payment_method = ?,
                    registration_date = ?, expiration_date = ?, membership_status = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, member.getMembershipMonths());
            ps.setInt(2, member.getBonusMonths());
            ps.setString(3, member.getCampaignCode() != null ? member.getCampaignCode() : "STANDARD");
            ps.setString(4, member.getCampaignName() != null ? member.getCampaignName() : "Standart Üyelik");
            ps.setDouble(5, member.getBasePrice());
            ps.setDouble(6, member.getDiscountAmount());
            ps.setDouble(7, member.getFinalPrice());
            ps.setString(8, member.getLastPaymentMethod());
            ps.setDate(9, Date.valueOf(member.getRegistrationDate()));
            ps.setDate(10, Date.valueOf(member.getExpirationDate()));
            ps.setString(11, member.getMembershipStatus());
            ps.setLong(12, member.getId());
            ps.executeUpdate();
        }
        return findById(member.getId()).orElseThrow();
    }

    @Override
    public Member update(Member member) throws SQLException {
        String sql = """
                UPDATE members
                SET first_name = ?, last_name = ?, gender = ?, birth_date = ?, phone = ?,
                    height_cm = ?, weight_kg = ?, membership_months = ?, bonus_months = ?,
                    campaign_code = ?, campaign_name = ?, base_price = ?, discount_amount = ?, final_price = ?,
                    last_payment_method = ?,
                    registration_date = ?, expiration_date = ?, membership_status = ?,
                    trainer_id = ?, trainer_preference = ?,
                    program_id = ?, bmi = ?, bmi_category = ?, photo_data = ?
                WHERE id = ?
                """;
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindMemberParams(ps, member);
            ps.setLong(25, member.getId());
            ps.executeUpdate();
        }
        return findById(member.getId()).orElse(member);
    }

    @Override
    public boolean deleteById(Long id) throws SQLException {
        String sql = "DELETE FROM members WHERE id = ?";
        try (Connection conn = databaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private void bindMemberParams(PreparedStatement ps, Member m) throws SQLException {
        ps.setString(1, m.getFirstName());
        ps.setString(2, m.getLastName());
        ps.setString(3, m.getGender());
        ps.setDate(4, Date.valueOf(m.getBirthDate()));
        ps.setString(5, m.getPhone());
        ps.setDouble(6, m.getHeightCm());
        ps.setDouble(7, m.getWeightKg());
        ps.setInt(8, m.getMembershipMonths());
        ps.setInt(9, m.getBonusMonths());
        ps.setString(10, m.getCampaignCode() != null ? m.getCampaignCode() : "STANDARD");
        ps.setString(11, m.getCampaignName() != null ? m.getCampaignName() : "Standart Üyelik");
        ps.setDouble(12, m.getBasePrice());
        ps.setDouble(13, m.getDiscountAmount());
        ps.setDouble(14, m.getFinalPrice());
        ps.setString(15, m.getLastPaymentMethod());
        ps.setDate(16, Date.valueOf(m.getRegistrationDate()));
        ps.setDate(17, Date.valueOf(m.getExpirationDate()));
        ps.setString(18, m.getMembershipStatus());
        if (m.getTrainerId() != null) {
            ps.setLong(19, m.getTrainerId());
        } else {
            ps.setNull(19, Types.BIGINT);
        }
        ps.setString(20, m.getTrainerPreference() != null ? m.getTrainerPreference() : "SAME_GENDER");
        if (m.getProgramId() != null) {
            ps.setLong(21, m.getProgramId());
        } else {
            ps.setNull(21, Types.BIGINT);
        }
        ps.setDouble(22, m.getBmi());
        ps.setString(23, m.getBmiCategory());
        if (m.getPhotoData() != null && !m.getPhotoData().isBlank()) {
            ps.setString(24, m.getPhotoData());
        } else {
            ps.setNull(24, Types.LONGVARCHAR);
        }
    }

    private Member mapRow(ResultSet rs) throws SQLException {
        Member m = new Member();
        m.setId(rs.getLong("id"));
        m.setFirstName(rs.getString("first_name"));
        m.setLastName(rs.getString("last_name"));
        m.setGender(rs.getString("gender"));
        Date dob = rs.getDate("birth_date");
        if (dob != null) {
            m.setBirthDate(dob.toLocalDate());
        }
        m.setPhone(rs.getString("phone"));
        m.setHeightCm(rs.getDouble("height_cm"));
        m.setWeightKg(rs.getDouble("weight_kg"));
        m.setMembershipMonths(rs.getInt("membership_months"));
        m.setBonusMonths(rs.getInt("bonus_months"));
        m.setCampaignCode(rs.getString("campaign_code"));
        m.setCampaignName(rs.getString("campaign_name"));
        m.setBasePrice(rs.getDouble("base_price"));
        m.setDiscountAmount(rs.getDouble("discount_amount"));
        m.setFinalPrice(rs.getDouble("final_price"));
        String payMethod = rs.getString("last_payment_method");
        m.setLastPaymentMethod((payMethod == null || payMethod.isBlank()) ? "CASH" : payMethod);
        Date regDate = rs.getDate("registration_date");
        if (regDate != null) {
            m.setRegistrationDate(regDate.toLocalDate());
        }
        Date expDate = rs.getDate("expiration_date");
        if (expDate != null) {
            m.setExpirationDate(expDate.toLocalDate());
        }
        m.setStoredStatus(rs.getString("membership_status"));
        long trainerId = rs.getLong("trainer_id");
        if (!rs.wasNull()) {
            m.setTrainerId(trainerId);
        }
        m.setTrainerName(rs.getString("trainer_name"));
        m.setTrainerGender(rs.getString("trainer_gender"));
        m.setTrainerPreference(rs.getString("trainer_preference"));
        long programId = rs.getLong("program_id");
        if (!rs.wasNull()) {
            m.setProgramId(programId);
        }
        m.setProgramName(rs.getString("program_name"));
        m.setBmi(rs.getDouble("bmi"));
        m.setBmiCategory(rs.getString("bmi_category"));
        m.setPhotoData(rs.getString("photo_data"));
        m.setTrainerNote(rs.getString("trainer_note"));
        m.setCustomProgramJson(rs.getString("custom_program_json"));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            m.setCreatedAt(created.toLocalDateTime());
        }
        return m;
    }
}
