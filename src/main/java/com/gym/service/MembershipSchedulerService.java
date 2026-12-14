package com.gym.service;

import com.gym.config.DatabaseConfig;
import com.gym.config.DatabaseInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Gerçek takvim günleri ilerledikçe (her gece 00:01 Europe/Istanbul saatinde)
 * tüm üyelerin veritabanındaki üyelik durumlarını (ACTIVE / EXPIRING_SOON / EXPIRED / UPCOMING)
 * otomatik olarak güncelleyen zamanlanmış servis.
 */
@Service
public class MembershipSchedulerService {

    private static final Logger log = LoggerFactory.getLogger(MembershipSchedulerService.class);

    private final DatabaseConfig databaseConfig;
    private final DatabaseInitializer databaseInitializer;

    public MembershipSchedulerService(DatabaseConfig databaseConfig, DatabaseInitializer databaseInitializer) {
        this.databaseConfig = databaseConfig;
        this.databaseInitializer = databaseInitializer;
    }

    @Scheduled(cron = "0 1 0 * * *", zone = "Europe/Istanbul")
    public void refreshDailyMembershipStatuses() {
        if (!databaseConfig.isConnected()) {
            return;
        }
        try (Connection conn = databaseConfig.getConnection()) {
            databaseInitializer.syncMemberStatuses(conn);
            log.info("Günlük üyelik süre ve durum kontrolü tamamlandı.");
        } catch (SQLException ex) {
            log.warn("Günlük üyelik durum güncellemesi başarısız: {}", ex.getMessage());
        }
    }
}
