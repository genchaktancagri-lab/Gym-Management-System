package com.gym.controller;

import com.gym.config.DatabaseConfig;
import com.gym.config.DatabaseInitializer;
import com.gym.model.dto.DbConfigRequest;
import com.gym.model.dto.DbStatusResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;

@RestController
@RequestMapping("/api/db")
public class DatabaseController {

    private final DatabaseConfig databaseConfig;
    private final DatabaseInitializer databaseInitializer;

    public DatabaseController(DatabaseConfig databaseConfig, DatabaseInitializer databaseInitializer) {
        this.databaseConfig = databaseConfig;
        this.databaseInitializer = databaseInitializer;
    }

    @GetMapping("/status")
    public ResponseEntity<DbStatusResponse> getStatus() {
        return ResponseEntity.ok(databaseConfig.checkCurrentStatus());
    }

    @PostMapping("/test")
    public ResponseEntity<DbStatusResponse> testConnection(@RequestBody DbConfigRequest request) {
        DbStatusResponse result = databaseConfig.testConnection(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/config")
    public ResponseEntity<DbStatusResponse> updateConfig(@RequestBody DbConfigRequest request) {
        DbStatusResponse test = databaseConfig.testConnection(request);
        if (!test.isConnected()) {
            return ResponseEntity.badRequest().body(test);
        }

        databaseConfig.applyConfig(request);
        try {
            databaseInitializer.initializeDatabase();
            DbStatusResponse status = databaseConfig.checkCurrentStatus();
            status.setMessage("MySQL bağlantısı güncellendi, tablolar ve başlangıç verileri başarıyla doğrulandı!");
            return ResponseEntity.ok(status);
        } catch (SQLException ex) {
            databaseConfig.markError(ex.getMessage());
            DbStatusResponse err = databaseConfig.checkCurrentStatus();
            err.setMessage("Bağlantı sağlandı ancak tablolar oluşturulurken hata oluştu.");
            err.setLastError(ex.getMessage());
            return ResponseEntity.internalServerError().body(err);
        }
    }
}
