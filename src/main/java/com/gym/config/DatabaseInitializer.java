package com.gym.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Uygulama açıldığında veya veritabanı ayarları güncellendiğinde
 * tabloları (workout_programs, trainers, members) otomatik oluşturur,
 * mevcut tablolara eksik sütunları (deneyim, fotoğraf, ücret/kampanya, durum) güvenle ekler
 * ve tablolar boşsa başlangıç verilerini (4 antrenör + 4 VKİ programı) yükler.
 */
@Component
public class DatabaseInitializer {

    private static final Logger log = LoggerFactory.getLogger(DatabaseInitializer.class);

    private final DatabaseConfig databaseConfig;

    public DatabaseInitializer(DatabaseConfig databaseConfig) {
        this.databaseConfig = databaseConfig;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            initializeDatabase();
            log.info("MySQL veritabanı bağlantısı kuruldu, tablolar, migrasyonlar ve başlangıç verileri hazır.");
        } catch (SQLException ex) {
            log.warn("Başlangıçta MySQL bağlantısı kurulamadı: {}. Kullanıcı web arayüzünden ayarları güncelleyebilir.", ex.getMessage());
        }
    }

    public synchronized void initializeDatabase() throws SQLException {
        try (Connection conn = databaseConfig.getConnection()) {
            createTables(conn);
            migrateExistingTables(conn);
            seedWorkoutProgramsIfEmpty(conn);
            seedTrainersIfEmpty(conn);
            backfillInitialPaymentsIfEmpty(conn);
            syncMemberStatuses(conn);
        }
    }

    private void createTables(Connection conn) throws SQLException {
        String createProgramsTable = """
                CREATE TABLE IF NOT EXISTS workout_programs (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    code VARCHAR(40) NOT NULL UNIQUE,
                    name VARCHAR(150) NOT NULL,
                    bmi_category VARCHAR(30) NOT NULL UNIQUE,
                    bmi_range VARCHAR(40) NOT NULL,
                    goal VARCHAR(255) NOT NULL,
                    difficulty VARCHAR(50) NOT NULL,
                    days_per_week INT NOT NULL DEFAULT 4,
                    weekly_plan_json LONGTEXT NOT NULL,
                    nutrition_advice TEXT NOT NULL,
                    notes TEXT
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """;

        String createAdminsTable = """
                CREATE TABLE IF NOT EXISTS admins (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    username VARCHAR(60) NOT NULL UNIQUE,
                    password_hash VARCHAR(128) NOT NULL,
                    full_name VARCHAR(120) NOT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """;

        String createTrainersTable = """
                CREATE TABLE IF NOT EXISTS trainers (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    first_name VARCHAR(80) NOT NULL,
                    last_name VARCHAR(80) NOT NULL,
                    gender ENUM('KADIN', 'ERKEK') NOT NULL,
                    birth_date DATE NOT NULL,
                    phone VARCHAR(30) NOT NULL,
                    specialty VARCHAR(120) NOT NULL,
                    experience_years INT NOT NULL DEFAULT 1,
                    max_capacity INT NOT NULL DEFAULT 12,
                    photo_data MEDIUMTEXT NULL,
                    password_hash VARCHAR(128) NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """;

        String createMembersTable = """
                CREATE TABLE IF NOT EXISTS members (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    first_name VARCHAR(80) NOT NULL,
                    last_name VARCHAR(80) NOT NULL,
                    gender ENUM('KADIN', 'ERKEK') NOT NULL,
                    birth_date DATE NOT NULL,
                    phone VARCHAR(30) NOT NULL,
                    height_cm DECIMAL(5,2) NOT NULL,
                    weight_kg DECIMAL(5,2) NOT NULL,
                    membership_months INT NOT NULL,
                    bonus_months INT NOT NULL DEFAULT 0,
                    campaign_code VARCHAR(40) NOT NULL DEFAULT 'STANDARD',
                    campaign_name VARCHAR(120) NOT NULL DEFAULT 'Standart Üyelik',
                    base_price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                    discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                    final_price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                    last_payment_method VARCHAR(20) NOT NULL DEFAULT 'CASH',
                    registration_date DATE NOT NULL,
                    expiration_date DATE NOT NULL,
                    membership_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                    trainer_id BIGINT NULL,
                    trainer_preference VARCHAR(20) NOT NULL DEFAULT 'SAME_GENDER',
                    program_id BIGINT NULL,
                    bmi DECIMAL(5,2) NOT NULL,
                    bmi_category VARCHAR(30) NOT NULL,
                    photo_data MEDIUMTEXT NULL,
                    password_hash VARCHAR(128) NULL,
                    trainer_note TEXT NULL,
                    custom_program_json LONGTEXT NULL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_members_trainer FOREIGN KEY (trainer_id)
                        REFERENCES trainers(id) ON DELETE SET NULL,
                    CONSTRAINT fk_members_program FOREIGN KEY (program_id)
                        REFERENCES workout_programs(id) ON DELETE SET NULL
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """;

        String createPaymentsTable = """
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

        String createLoginLogsTable = """
                CREATE TABLE IF NOT EXISTS login_logs (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    user_id BIGINT NOT NULL,
                    full_name VARCHAR(160) NOT NULL,
                    role VARCHAR(20) NOT NULL,
                    login_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """;

        String createTrainerProgramsTable = """
                CREATE TABLE IF NOT EXISTS trainer_programs (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    trainer_id BIGINT NOT NULL,
                    code VARCHAR(40) NOT NULL,
                    name VARCHAR(150) NOT NULL,
                    goal VARCHAR(255) NOT NULL,
                    difficulty VARCHAR(50) NOT NULL DEFAULT 'Orta Seviye',
                    days_per_week INT NOT NULL DEFAULT 4,
                    weekly_plan_json LONGTEXT NOT NULL,
                    nutrition_advice TEXT NOT NULL,
                    notes TEXT NULL,
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_trainer_programs_trainer FOREIGN KEY (trainer_id)
                        REFERENCES trainers(id) ON DELETE CASCADE
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """;

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(createAdminsTable);
            stmt.execute(createProgramsTable);
            stmt.execute(createTrainersTable);
            stmt.execute(createMembersTable);
            stmt.execute(createPaymentsTable);
            stmt.execute(createLoginLogsTable);
            stmt.execute(createTrainerProgramsTable);
        }
    }

    /**
     * Daha önce oluşturulmuş mevcut tablolarda yeni sütunlar eksikse güvenle ekler.
     */
    private void migrateExistingTables(Connection conn) throws SQLException {
        // Trainers yeni sütunlar
        boolean addedExperience = addColumnIfMissing(conn, "trainers", "experience_years", "INT NOT NULL DEFAULT 1 AFTER specialty");
        addColumnIfMissing(conn, "trainers", "photo_data", "MEDIUMTEXT NULL AFTER max_capacity");
        addColumnIfMissing(conn, "trainers", "password_hash", "VARCHAR(128) NULL AFTER photo_data");

        if (addedExperience) {
            // Mevcut örnek antrenörlere çeşitli deneyim yılları ata ki farklı rozetler görünsün
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("UPDATE trainers SET experience_years = 4 WHERE first_name = 'Selin' AND last_name = 'Kaya'");
                stmt.executeUpdate("UPDATE trainers SET experience_years = 7 WHERE first_name = 'Zeynep' AND last_name = 'Arslan'");
                stmt.executeUpdate("UPDATE trainers SET experience_years = 11 WHERE first_name = 'Emre' AND last_name = 'Yılmaz'");
                stmt.executeUpdate("UPDATE trainers SET experience_years = 2 WHERE first_name = 'Burak' AND last_name = 'Demir'");
            }
        }

        // Members yeni sütunlar
        addColumnIfMissing(conn, "members", "bonus_months", "INT NOT NULL DEFAULT 0 AFTER membership_months");
        addColumnIfMissing(conn, "members", "campaign_code", "VARCHAR(40) NOT NULL DEFAULT 'STANDARD' AFTER bonus_months");
        addColumnIfMissing(conn, "members", "campaign_name", "VARCHAR(120) NOT NULL DEFAULT 'Standart Üyelik' AFTER campaign_code");
        addColumnIfMissing(conn, "members", "base_price", "DECIMAL(10,2) NOT NULL DEFAULT 0.00 AFTER campaign_name");
        addColumnIfMissing(conn, "members", "discount_amount", "DECIMAL(10,2) NOT NULL DEFAULT 0.00 AFTER base_price");
        addColumnIfMissing(conn, "members", "final_price", "DECIMAL(10,2) NOT NULL DEFAULT 0.00 AFTER discount_amount");
        addColumnIfMissing(conn, "members", "last_payment_method", "VARCHAR(20) NOT NULL DEFAULT 'CASH' AFTER final_price");
        addColumnIfMissing(conn, "members", "membership_status", "VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' AFTER expiration_date");
        addColumnIfMissing(conn, "members", "photo_data", "MEDIUMTEXT NULL AFTER bmi_category");
        addColumnIfMissing(conn, "members", "password_hash", "VARCHAR(128) NULL AFTER photo_data");
        addColumnIfMissing(conn, "members", "trainer_note", "TEXT NULL AFTER password_hash");
        addColumnIfMissing(conn, "members", "custom_program_json", "LONGTEXT NULL AFTER trainer_note");

        // Varsayılan admin hesabı & şifresiz mevcut üye/antrenörlere varsayılan şifre (123456)
        seedDefaultAdminIfEmpty(conn);
        String defaultHash = PasswordUtil.hashPassword(PasswordUtil.DEFAULT_USER_PASSWORD);
        try (PreparedStatement ps1 = conn.prepareStatement("UPDATE trainers SET password_hash = ? WHERE password_hash IS NULL OR password_hash = ''");
             PreparedStatement ps2 = conn.prepareStatement("UPDATE members SET password_hash = ? WHERE password_hash IS NULL OR password_hash = ''")) {
            ps1.setString(1, defaultHash);
            ps1.executeUpdate();
            ps2.setString(1, defaultHash);
            ps2.executeUpdate();
        }
    }

    private boolean addColumnIfMissing(Connection conn, String tableName, String columnName, String definition) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        String catalog = conn.getCatalog();
        try (ResultSet rs = meta.getColumns(catalog, null, tableName, columnName)) {
            if (rs.next()) {
                return false;
            }
        }
        String sql = "ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + definition;
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
            log.info("Veritabanı migrasyonu: {}.{} sütunu eklendi.", tableName, columnName);
            return true;
        }
    }

    /**
     * Gerçek bugünün tarihine göre tüm üyelerin veritabanındaki membership_status alanını senkronize eder.
     */
    public void syncMemberStatuses(Connection conn) throws SQLException {
        String sql = """
                UPDATE members
                SET membership_status = CASE
                    WHEN expiration_date < CURDATE() THEN 'EXPIRED'
                    WHEN registration_date > CURDATE() THEN 'UPCOMING'
                    WHEN DATEDIFF(expiration_date, CURDATE()) <= 14 THEN 'EXPIRING_SOON'
                    ELSE 'ACTIVE'
                END
                """;
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    private void seedWorkoutProgramsIfEmpty(Connection conn) throws SQLException {
        if (getRowCount(conn, "workout_programs") > 0) {
            return;
        }

        String insertSql = """
                INSERT INTO workout_programs
                (code, name, bmi_category, bmi_range, goal, difficulty, days_per_week, weekly_plan_json, nutrition_advice, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
            insertProgram(ps,
                    "BULK-01",
                    "Kilo Alma & Kas Kütlesi (Bulking) Programı",
                    "UNDERWEIGHT",
                    "VKİ < 18.5",
                    "Sağlıklı kalori fazlası ve progresif ağırlık antrenmanları ile temiz kas kütlesi kazanımı",
                    "Başlangıç - Orta",
                    4,
                    """
                    [
                      {"day":"Pazartesi","focus":"Göğüs & Triceps (İtiş)","exercises":[
                        {"name":"Barbell Bench Press","sets":"4","reps":"8-10","rest":"90 sn"},
                        {"name":"Incline Dumbbell Press","sets":"3","reps":"10-12","rest":"75 sn"},
                        {"name":"Dumbbell Fly","sets":"3","reps":"12","rest":"60 sn"},
                        {"name":"Rope Triceps Pushdown","sets":"3","reps":"10-12","rest":"60 sn"},
                        {"name":"Overhead Dumbbell Extension","sets":"3","reps":"10-12","rest":"60 sn"}
                      ]},
                      {"day":"Salı","focus":"Sırt & Biceps (Çekiş)","exercises":[
                        {"name":"Lat Pulldown (Geniş Tutuş)","sets":"4","reps":"8-10","rest":"90 sn"},
                        {"name":"Seated Cable Row","sets":"4","reps":"10","rest":"75 sn"},
                        {"name":"One-Arm Dumbbell Row","sets":"3","reps":"10-12","rest":"60 sn"},
                        {"name":"EZ-Bar Biceps Curl","sets":"3","reps":"10-12","rest":"60 sn"},
                        {"name":"Hammer Curl","sets":"3","reps":"12","rest":"60 sn"}
                      ]},
                      {"day":"Perşembe","focus":"Bacak & Kalça (Alt Vücut)","exercises":[
                        {"name":"Goblet veya Barbell Squat","sets":"4","reps":"8-10","rest":"120 sn"},
                        {"name":"Leg Press","sets":"4","reps":"10-12","rest":"90 sn"},
                        {"name":"Romanian Deadlift (RDL)","sets":"3","reps":"10","rest":"90 sn"},
                        {"name":"Leg Curl","sets":"3","reps":"12","rest":"60 sn"},
                        {"name":"Standing Calf Raise","sets":"4","reps":"15","rest":"45 sn"}
                      ]},
                      {"day":"Cumartesi","focus":"Omuz & Karın (Core)","exercises":[
                        {"name":"Seated Dumbbell Shoulder Press","sets":"4","reps":"8-10","rest":"90 sn"},
                        {"name":"Dumbbell Lateral Raise","sets":"4","reps":"12-15","rest":"60 sn"},
                        {"name":"Face Pull","sets":"3","reps":"15","rest":"60 sn"},
                        {"name":"Hanging Knee Raise","sets":"3","reps":"12-15","rest":"45 sn"},
                        {"name":"Weighted Plank","sets":"3","reps":"45 sn","rest":"45 sn"}
                      ]}
                    ]
                    """,
                    "Günlük ihtiyacınızın 350-500 kcal üzerinde beslenin. Her öğünde kaliteli protein (tavuk, kırmızı et, yumurta, balık, lor peyniri) ve kompleks karbonhidrat (yulaf, pirinç, tam buğday makarna, patates) tüketin. Ara öğünlerde fıstık ezmesi, muz, badem ve sütlü shake ile kalori alımını destekleyin.",
                    "Aşırı kardiyodan kaçının; ısınma için antrenman öncesi 5-8 dk hafif yürüyüş yeterlidir. Her hafta ağırlıkları kontrollü şekilde %2-5 artırmayı hedefleyin."
            );

            insertProgram(ps,
                    "FIT-02",
                    "Form Koruma & Atletik Fit Program",
                    "NORMAL",
                    "VKİ 18.5 - 24.9",
                    "Kas tonusunu artırma, fonksiyonel kuvvet, esneklik ve yüksek kardiyovasküler form",
                    "Orta Seviye",
                    4,
                    """
                    [
                      {"day":"Pazartesi","focus":"Üst Vücut Kuvvet","exercises":[
                        {"name":"Incline Dumbbell Press","sets":"4","reps":"10-12","rest":"75 sn"},
                        {"name":"Pull-Up veya Assisted Lat Pulldown","sets":"4","reps":"10","rest":"75 sn"},
                        {"name":"Dumbbell Shoulder Press","sets":"3","reps":"10-12","rest":"60 sn"},
                        {"name":"Seated Cable Row","sets":"3","reps":"12","rest":"60 sn"},
                        {"name":"Push-Up (Şınav)","sets":"3","reps":"Max","rest":"60 sn"}
                      ]},
                      {"day":"Çarşamba","focus":"Alt Vücut & Kalça","exercises":[
                        {"name":"Back Squat veya Bulgarian Split Squat","sets":"4","reps":"10","rest":"90 sn"},
                        {"name":"Hip Thrust","sets":"4","reps":"12","rest":"75 sn"},
                        {"name":"Walking Lunges","sets":"3","reps":"12/bacak","rest":"60 sn"},
                        {"name":"Leg Extension + Leg Curl (Süperset)","sets":"3","reps":"12+12","rest":"75 sn"},
                        {"name":"Plank + Side Plank","sets":"3","reps":"45 sn","rest":"45 sn"}
                      ]},
                      {"day":"Cuma","focus":"Tüm Vücut Fonksiyonel & Core","exercises":[
                        {"name":"Kettlebell Swing","sets":"4","reps":"15","rest":"60 sn"},
                        {"name":"Dumbbell Thruster","sets":"3","reps":"12","rest":"75 sn"},
                        {"name":"TRX veya Inverted Row","sets":"3","reps":"12","rest":"60 sn"},
                        {"name":"Farmer's Walk","sets":"3","reps":"30 metre","rest":"60 sn"},
                        {"name":"Bicycle Crunch & Russian Twist","sets":"3","reps":"20","rest":"45 sn"}
                      ]},
                      {"day":"Cumartesi","focus":"Atletik Kardiyo & Mobilite","exercises":[
                        {"name":"Orta Tempo Koşu / Eliptik","sets":"1","reps":"25 dk","rest":"-"},
                        {"name":"Kürek (Rowing Machine) İnterval","sets":"6","reps":"1 dk hızlı / 1 dk yavaş","rest":"60 sn"},
                        {"name":"Dinamik Esneme & Foam Roller","sets":"1","reps":"15 dk","rest":"-"}
                      ]}
                    ]
                    """,
                    "Dengeli makro dağılımı (%40 kompleks karbonhidrat, %30 yağsız protein, %30 sağlıklı yağlar) uygulayın. Antrenman sonrası 1 saat içinde protein ve karbonhidrat içeren bir öğün tercih edin. Günde en az 2.5 litre su tüketin.",
                    "Kuvvet ve kondisyonu dengede tutan programdır. Ayda bir vücut ölçümlerini güncelleyerek hedefe göre ağırlık veya kardiyo süresini optimize edin."
            );

            insertProgram(ps,
                    "BURN-03",
                    "Yağ Yakımı & Kondisyon Programı",
                    "OVERWEIGHT",
                    "VKİ 25.0 - 29.9",
                    "Kas kütlesini koruyarak sürdürülebilir yağ yakımı, metabolizma hızlandırma ve yüksek kondisyon",
                    "Orta - Dinamik",
                    5,
                    """
                    [
                      {"day":"Pazartesi","focus":"Tüm Vücut Devre (Metabolik Ağırlık)","exercises":[
                        {"name":"Goblet Squat","sets":"4","reps":"12-15","rest":"45 sn"},
                        {"name":"Chest Press Makinesi","sets":"4","reps":"12-15","rest":"45 sn"},
                        {"name":"Lat Pulldown","sets":"4","reps":"12-15","rest":"45 sn"},
                        {"name":"Dumbbell Step-Up","sets":"3","reps":"12/bacak","rest":"45 sn"},
                        {"name":"Eğimli Yürüyüş (Incline Treadmill)","sets":"1","reps":"20 dk (%8 eğim)","rest":"-"}
                      ]},
                      {"day":"Salı","focus":"Kardiyo & Core Yağ Yakımı","exercises":[
                        {"name":"Eliptik Bisiklet (Orta-Yüksek Tempo)","sets":"1","reps":"30 dk","rest":"-"},
                        {"name":"Mountain Climbers","sets":"3","reps":"30 sn","rest":"30 sn"},
                        {"name":"Dead Bug","sets":"3","reps":"12/taraf","rest":"30 sn"},
                        {"name":"Plank","sets":"3","reps":"40 sn","rest":"30 sn"}
                      ]},
                      {"day":"Perşembe","focus":"Üst Vücut & HIIT Finisher","exercises":[
                        {"name":"Dumbbell Shoulder Press","sets":"3","reps":"12-15","rest":"45 sn"},
                        {"name":"Seated Cable Row","sets":"4","reps":"12-15","rest":"45 sn"},
                        {"name":"Incline Push-Up","sets":"3","reps":"12-15","rest":"45 sn"},
                        {"name":"Cable Triceps + Biceps Süperset","sets":"3","reps":"12+12","rest":"45 sn"},
                        {"name":"Bisiklet İnterval (30 sn hızlı / 60 sn yavaş)","sets":"8","reps":"Tur","rest":"-"}
                      ]},
                      {"day":"Cuma","focus":"Alt Vücut & Kalça Aktivasyon","exercises":[
                        {"name":"Leg Press","sets":"4","reps":"15","rest":"60 sn"},
                        {"name":"Glute Bridge","sets":"4","reps":"15","rest":"45 sn"},
                        {"name":"Dumbbell RDL","sets":"3","reps":"12","rest":"60 sn"},
                        {"name":"Cable Woodchopper","sets":"3","reps":"12/taraf","rest":"45 sn"},
                        {"name":"Tempolu Yürüyüş","sets":"1","reps":"20 dk","rest":"-"}
                      ]},
                      {"day":"Cumartesi","focus":"Aktif Yağ Yakımı Kardiyo","exercises":[
                        {"name":"Düşük-Orta Nabız (Zone 2) Kardiyo","sets":"1","reps":"40 dk","rest":"-"},
                        {"name":"Tüm Vücut Esneme","sets":"1","reps":"10 dk","rest":"-"}
                      ]}
                    ]
                    """,
                    "Günlük kalori ihtiyacınızın 400-500 kcal altında dengeli bir açık oluşturun. Şekerli içecekler, beyaz un ve paketli atıştırmalıklardan uzak durun. Kas kaybını önlemek için kilo başına 1.6-1.8 gr protein ve bol lifli sebze tüketin.",
                    "Ağırlık antrenmanı sonrası yapılan eğimli yürüyüş yağ yakım verimliliğini artırır. Günlük 8.000-10.000 adım hedefi koyun."
            );

            insertProgram(ps,
                    "CARE-04",
                    "Düşük Etkili Kardiyo & Başlangıç Destek Programı",
                    "OBESE",
                    "VKİ >= 30.0",
                    "Eklem dostu (düşük darbeli) hareketlerle güvenli kilo kaybı, postür güçlendirme ve nefes kapasitesi artışı",
                    "Başlangıç / Eklem Dostu",
                    4,
                    """
                    [
                      {"day":"Pazartesi","focus":"Eklem Dostu Kardiyo & Üst Vücut Makine","exercises":[
                        {"name":"Yatay (Recumbent) Bisiklet","sets":"1","reps":"15-20 dk (hafif-orta)","rest":"-"},
                        {"name":"Seated Chest Press Makinesi","sets":"3","reps":"12-15","rest":"60 sn"},
                        {"name":"Seated Row Makinesi","sets":"3","reps":"12-15","rest":"60 sn"},
                        {"name":"Wall Push-Up (Duvar Şınavı)","sets":"3","reps":"10-12","rest":"60 sn"},
                        {"name":"Oturarak Omuz Yan Açış (Hafif Ağırlık)","sets":"3","reps":"12","rest":"60 sn"}
                      ]},
                      {"day":"Çarşamba","focus":"Düşük Etkili Alt Vücut & Denge","exercises":[
                        {"name":"Düz Zemin Kontrollü Yürüyüş","sets":"1","reps":"20 dk","rest":"-"},
                        {"name":"Box / Sandalye Squat (Destekli)","sets":"3","reps":"10-12","rest":"75 sn"},
                        {"name":"Leg Press (Hafif-Orta Ağırlık)","sets":"3","reps":"12-15","rest":"75 sn"},
                        {"name":"Seated Leg Curl","sets":"3","reps":"12","rest":"60 sn"},
                        {"name":"Ayakta Calf Raise (Destekli)","sets":"3","reps":"15","rest":"45 sn"}
                      ]},
                      {"day":"Cuma","focus":"Postür, Core & Kardiyo","exercises":[
                        {"name":"Eliptik veya Yatay Bisiklet","sets":"1","reps":"20 dk","rest":"-"},
                        {"name":"Lat Pulldown (Kontrollü)","sets":"3","reps":"12","rest":"60 sn"},
                        {"name":"Bird-Dog (Diz Üstü Denge)","sets":"3","reps":"10/taraf","rest":"45 sn"},
                        {"name":"Incline Plank (Sehpa Destekli)","sets":"3","reps":"20-30 sn","rest":"45 sn"},
                        {"name":"Nefes ve Esneme Egzersizleri","sets":"1","reps":"10 dk","rest":"-"}
                      ]},
                      {"day":"Pazar","focus":"Aktif Dinlenme & Yürüyüş","exercises":[
                        {"name":"Açık Hava veya Bantta Hafif Yürüyüş","sets":"1","reps":"30 dk","rest":"-"},
                        {"name":"Omuz, Kalça ve Bel Mobilite Esnemesi","sets":"1","reps":"15 dk","rest":"-"}
                      ]}
                    ]
                    """,
                    "Sürdürülebilir ve şok diyet içermeyen düzenli 3 ana öğün planı uygulayın. Tabağın yarısını sebze/salata, çeyreğini kaliteli protein, çeyreğini tam tahıllarla doldurun. Akşam geç saatte ağır öğünlerden kaçının ve günde 3 litreye yakın su için.",
                    "Zıplama ve yüksek darbeli koşu hareketlerinden başlangıç aşamasında kaçının. Diz ve bel sağlığını korumak için tüm makine ayarlarını antrenör eşliğinde yapın."
            );
        }
        log.info("4 adet VKİ bazlı başlangıç antrenman programı eklendi.");
    }

    private void insertProgram(PreparedStatement ps, String code, String name, String bmiCategory,
                               String bmiRange, String goal, String difficulty, int daysPerWeek,
                               String weeklyPlanJson, String nutritionAdvice, String notes) throws SQLException {
        ps.setString(1, code);
        ps.setString(2, name);
        ps.setString(3, bmiCategory);
        ps.setString(4, bmiRange);
        ps.setString(5, goal);
        ps.setString(6, difficulty);
        ps.setInt(7, daysPerWeek);
        ps.setString(8, weeklyPlanJson.trim());
        ps.setString(9, nutritionAdvice);
        ps.setString(10, notes);
        ps.executeUpdate();
    }

    private void seedDefaultAdminIfEmpty(Connection conn) throws SQLException {
        if (getRowCount(conn, "admins") > 0) {
            return;
        }
        String sql = "INSERT INTO admins (username, password_hash, full_name) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "admin");
            ps.setString(2, PasswordUtil.hashPassword(PasswordUtil.DEFAULT_ADMIN_PASSWORD));
            ps.setString(3, "Salon Yöneticisi");
            ps.executeUpdate();
        }
        log.info("Varsayılan yönetici hesabı oluşturuldu (kullanıcı adı: admin).");
    }

    private void seedTrainersIfEmpty(Connection conn) throws SQLException {
        if (getRowCount(conn, "trainers") > 0) {
            return;
        }

        String sql = """
                INSERT INTO trainers (first_name, last_name, gender, birth_date, phone, specialty, experience_years, max_capacity, password_hash)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String defaultHash = PasswordUtil.hashPassword(PasswordUtil.DEFAULT_USER_PASSWORD);

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            // 2 Kadın Antrenör
            insertTrainer(ps, "Selin", "Kaya", "KADIN", "1994-05-14", "0532 410 22 11", "Pilates & Fonksiyonel Antrenman", 4, 12, defaultHash);
            insertTrainer(ps, "Zeynep", "Arslan", "KADIN", "1992-11-03", "0533 520 33 44", "Kilo Verme & Fitness", 7, 15, defaultHash);
            // 2 Erkek Antrenör
            insertTrainer(ps, "Emre", "Yılmaz", "ERKEK", "1990-03-21", "0535 612 78 90", "Hipertrofi / Kas Geliştirme", 11, 15, defaultHash);
            insertTrainer(ps, "Burak", "Demir", "ERKEK", "1993-08-19", "0536 745 19 82", "Fitness & Kondisyon", 2, 12, defaultHash);
        }
        log.info("4 adet örnek antrenör (2 kadın, 2 erkek) deneyim yılları ve varsayılan şifreyle eklendi.");
    }

    private void insertTrainer(PreparedStatement ps, String firstName, String lastName, String gender,
                               String birthDate, String phone, String specialty, int experienceYears,
                               int maxCapacity, String passwordHash) throws SQLException {
        ps.setString(1, firstName);
        ps.setString(2, lastName);
        ps.setString(3, gender);
        ps.setDate(4, java.sql.Date.valueOf(birthDate));
        ps.setString(5, phone);
        ps.setString(6, specialty);
        ps.setInt(7, experienceYears);
        ps.setInt(8, maxCapacity);
        ps.setString(9, passwordHash);
        ps.executeUpdate();
    }

    /**
     * Ödemeler tablosu ilk kez oluşturulduğunda mevcut üyelerin ilk kayıt ödemelerini geriye dönük doldurur.
     */
    private void backfillInitialPaymentsIfEmpty(Connection conn) throws SQLException {
        if (getRowCount(conn, "payments") > 0 || getRowCount(conn, "members") == 0) {
            return;
        }
        String sql = """
                INSERT INTO payments
                (member_id, member_name, package_name, membership_months, campaign_code, transaction_type, amount, payment_method, created_at)
                SELECT
                    id,
                    CONCAT(first_name, ' ', last_name),
                    CASE
                        WHEN bonus_months > 0 THEN CONCAT(membership_months, '+', bonus_months, ' Ay — ', campaign_name)
                        ELSE CONCAT(membership_months, ' Ay — ', campaign_name)
                    END,
                    membership_months,
                    COALESCE(campaign_code, 'STANDARD'),
                    'NEW_REGISTRATION',
                    final_price,
                    COALESCE(NULLIF(last_payment_method, ''), 'CASH'),
                    COALESCE(created_at, NOW())
                FROM members
                WHERE final_price > 0
                """;
        try (Statement stmt = conn.createStatement()) {
            int inserted = stmt.executeUpdate(sql);
            if (inserted > 0) {
                log.info("Mevcut {} üyenin başlangıç ödeme kaydı payments tablosuna aktarıldı.", inserted);
            }
        }
    }

    private int getRowCount(Connection conn, String tableName) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + tableName)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
