package com.gym.config;

import com.gym.model.dto.DbConfigRequest;
import com.gym.model.dto.DbStatusResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Saf JDBC (DriverManager + mysql-connector-j) veritabanı bağlantı yöneticisi.
 * application.properties değerlerini okur ve web arayüzünden canlı olarak güncellenebilir.
 */
@Component
public class DatabaseConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConfig.class);
    private static final Pattern JDBC_URL_PATTERN =
            Pattern.compile("^jdbc:mysql://([^:/?]+)(?::(\\d+))?/([^?]+).*$");
    private static final Path OVERRIDE_FILE = Paths.get("gym-db-config.properties");
    private static final Path FALLBACK_OVERRIDE_FILE = Paths.get("sporsalonuv2", "gym-db-config.properties");

    @Value("${db.url:jdbc:mysql://localhost:3306/gym_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true}")
    private String configuredUrl;

    @Value("${db.username:root}")
    private String configuredUsername;

    @Value("${db.password:}")
    private String configuredPassword;

    private volatile String url;
    private volatile String host = "localhost";
    private volatile int port = 3306;
    private volatile String databaseName = "gym_db";
    private volatile String username;
    private volatile String password;

    private volatile boolean connected = false;
    private volatile String lastError = null;

    @PostConstruct
    public void init() {
        DriverManager.setLoginTimeout(5);
        this.url = configuredUrl;
        this.username = configuredUsername;
        this.password = configuredPassword;
        parseUrlComponents(this.url);
        loadOverrideIfPresent();
    }

    private Path resolveOverrideFile() {
        if (Files.exists(OVERRIDE_FILE)) {
            return OVERRIDE_FILE;
        }
        if (Files.exists(FALLBACK_OVERRIDE_FILE)) {
            return FALLBACK_OVERRIDE_FILE;
        }
        return OVERRIDE_FILE;
    }

    private void loadOverrideIfPresent() {
        Path file = resolveOverrideFile();
        if (!Files.exists(file)) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
            String overrideUrl = props.getProperty("db.url");
            String overrideUser = props.getProperty("db.username");
            String overridePass = props.getProperty("db.password");
            if (overrideUrl != null && !overrideUrl.isBlank()) {
                this.url = overrideUrl.trim();
                parseUrlComponents(this.url);
            }
            if (overrideUser != null && !overrideUser.isBlank()) {
                this.username = overrideUser.trim();
            }
            if (overridePass != null) {
                this.password = overridePass;
            }
            log.info("Kaydedilmiş özel MySQL bağlantı ayarları (gym-db-config.properties) yüklendi.");
        } catch (IOException e) {
            log.warn("Özel veritabanı yapılandırma dosyası okunamadı: {}", e.getMessage());
        }
    }

    private void saveOverride() {
        Properties props = new Properties();
        props.setProperty("db.url", this.url);
        props.setProperty("db.username", this.username);
        props.setProperty("db.password", this.password == null ? "" : this.password);
        try (OutputStream out = Files.newOutputStream(resolveOverrideFile())) {
            props.store(out, "Gym Management System - Runtime MySQL Connection Override");
        } catch (IOException e) {
            log.warn("Veritabanı ayarları dosyaya kaydedilemedi: {}", e.getMessage());
        }
    }

    public synchronized Connection getConnection() throws SQLException {
        try {
            Connection conn = DriverManager.getConnection(this.url, this.username, this.password);
            this.connected = true;
            this.lastError = null;
            return conn;
        } catch (SQLException ex) {
            this.connected = false;
            this.lastError = simplifySqlError(ex);
            throw ex;
        }
    }

    public DbStatusResponse testConnection(DbConfigRequest request) {
        String testHost = defaultIfBlank(request.getHost(), "localhost");
        int testPort = (request.getPort() == null || request.getPort() <= 0) ? 3306 : request.getPort();
        String testDb = defaultIfBlank(request.getDatabaseName(), "gym_db");
        String testUser = defaultIfBlank(request.getUsername(), "root");
        String testPass = request.getPassword() == null ? "" : request.getPassword();
        String testUrl = buildJdbcUrl(testHost, testPort, testDb);

        try (Connection conn = DriverManager.getConnection(testUrl, testUser, testPass)) {
            boolean valid = conn.isValid(3);
            if (valid) {
                return new DbStatusResponse(true, testHost, testPort, testDb, testUser, testUrl,
                        "MySQL bağlantısı başarıyla doğrulandı!", null);
            }
            return new DbStatusResponse(false, testHost, testPort, testDb, testUser, testUrl,
                    "Bağlantı doğrulaması başarısız oldu.", "Bağlantı yanıt vermedi.");
        } catch (SQLException ex) {
            String err = simplifySqlError(ex);
            return new DbStatusResponse(false, testHost, testPort, testDb, testUser, testUrl,
                    "MySQL sunucusuna bağlanılamadı.", err);
        }
    }

    public synchronized void applyConfig(DbConfigRequest request) {
        String newHost = defaultIfBlank(request.getHost(), "localhost");
        int newPort = (request.getPort() == null || request.getPort() <= 0) ? 3306 : request.getPort();
        String newDb = defaultIfBlank(request.getDatabaseName(), "gym_db");
        String newUser = defaultIfBlank(request.getUsername(), "root");
        String newPass = request.getPassword() == null ? "" : request.getPassword();

        this.host = newHost;
        this.port = newPort;
        this.databaseName = newDb;
        this.username = newUser;
        this.password = newPass;
        this.url = buildJdbcUrl(newHost, newPort, newDb);
        saveOverride();
    }

    public DbStatusResponse checkCurrentStatus() {
        try (Connection conn = getConnection()) {
            boolean ok = conn.isValid(3);
            this.connected = ok;
            if (ok) {
                this.lastError = null;
                return new DbStatusResponse(true, host, port, databaseName, username, url,
                        "MySQL veritabanına bağlı.", null);
            }
            this.lastError = "Bağlantı geçerli değil.";
        } catch (SQLException ex) {
            this.connected = false;
            this.lastError = simplifySqlError(ex);
        }
        return new DbStatusResponse(false, host, port, databaseName, username, url,
                "MySQL bağlantısı kurulamadı. Lütfen bağlantı bilgilerini kontrol edin.", lastError);
    }

    public String buildJdbcUrl(String host, int port, String dbName) {
        return "jdbc:mysql://" + host + ":" + port + "/" + dbName
                + "?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8";
    }

    private void parseUrlComponents(String jdbcUrl) {
        if (jdbcUrl == null) {
            return;
        }
        Matcher matcher = JDBC_URL_PATTERN.matcher(jdbcUrl.trim());
        if (matcher.matches()) {
            this.host = matcher.group(1);
            this.port = matcher.group(2) != null ? Integer.parseInt(matcher.group(2)) : 3306;
            this.databaseName = matcher.group(3);
        }
    }

    private String simplifySqlError(SQLException ex) {
        String msg = ex.getMessage();
        if (msg == null) {
            return "Bilinmeyen SQL hatası";
        }
        if (msg.contains("Access denied")) {
            return "Erişim reddedildi: MySQL kullanıcı adı veya şifre hatalı. (" + msg + ")";
        }
        if (msg.contains("Communications link failure") || msg.contains("Connection refused")) {
            return "MySQL sunucusuna ulaşılamıyor (" + host + ":" + port + "). MySQL servisinin çalıştığından emin olun.";
        }
        return msg;
    }

    private String defaultIfBlank(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    public boolean isConnected() {
        return connected;
    }

    public String getLastError() {
        return lastError;
    }

    public void markError(String error) {
        this.connected = false;
        this.lastError = error;
    }

    public String getUrl() {
        return url;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getDatabaseName() {
        return databaseName;
    }

    public String getUsername() {
        return username;
    }
}
