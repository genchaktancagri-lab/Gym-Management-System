# PulseFit Pro — Modern Spor Salonu Yönetim Sistemi (Gym Management System)

Arka planda **Java (JDK 17+) + Spring Boot Web + Saf JDBC (MySQL)**, ön yüzünde ise koyu temalı, tamamen responsive **HTML5, CSS3 ve Vanilla JavaScript** kullanan uçtan uca bir spor salonu yönetim uygulamasıdır.

## Özellikler

- **Üye Yönetimi (CRUD):** Ad, soyad, doğum tarihi (otomatik yaş hesabı), kadın/erkek cinsiyet ayrımı ve hızlı filtreleme, boy/kilo, telefon, 1/3/6/12 aylık üyelik süresi ve otomatik bitiş tarihi / kalan gün takibi.
- **Antrenör Yönetimi (CRUD):** Uzmanlık alanı, maksimum üye kapasitesi, anlık atanmış üye sayısı ve görsel doluluk oranı takibi.
- **Otomatik Antrenör Atama (İş Yükü Dengeleme):** Yeni üye kaydedildiğinde önce aynı cinsiyetteki (veya "Fark Etmez" tercihine göre tüm) kapasitesi dolmamış antrenörler arasından **mevcut üye sayısı en az olan** antrenörü otomatik atar. Aynı cinsiyette müsait antrenör kalmadıysa diğer müsait antrenöre yönlendirip kullanıcıyı bilgilendirir. Düzenleme ekranından manuel değişiklik de yapılabilir.
- **VKİ (BMI) Bazlı Otomatik Program Önerisi:** Boy ve kiloya göre VKİ değerini hesaplar (`Zayıf`, `Normal`, `Fazla Kilolu`, `Obezite`), uygun haftalık antrenman planını ve beslenme önerisini üyeye otomatik tanımlar. "Programı Gör" penceresinde kişiselleştirilmiş günlük kalori, protein, su ve ideal kilo aralığı da gösterilir.
- **Otomatik Veritabanı Kurulumu ve Seed Data:** Uygulama MySQL'e bağlandığında `gym_db` veritabanını ve `workout_programs`, `trainers`, `members` tablolarını otomatik oluşturur; boşsa **4 örnek antrenör (2 kadın, 2 erkek)** ve **4 VKİ programını** otomatik ekler.
- **Web Üzerinden MySQL Ayarları:** Başlangıçta MySQL bağlantısı kurulamazsa (örneğin şifre farklıysa) otomatik açılan **"Veritabanı Bağlantı Ayarları"** ekranından Host, Port, Kullanıcı Adı ve Şifre test edilip anında güncellenebilir.

---

## Proje Mimarisi (OOP & Saf JDBC)

```text
src/main/java/com/gym/
├── GymManagementApplication.java   # Spring Boot başlangıç sınıfı
├── config/
│   ├── DatabaseConfig.java         # Saf JDBC (DriverManager) bağlantı & canlı ayar yönetimi
│   └── DatabaseInitializer.java    # Otomatik tablo oluşturma ve başlangıç (seed) verileri
├── model/
│   ├── Person.java                 # Abstract üst sınıf (Kalıtım & Kapsülleme)
│   ├── Member.java                 # Person alt sınıfı
│   ├── Trainer.java                # Person alt sınıfı
│   ├── WorkoutProgram.java         # Haftalık antrenman programı modeli
│   ├── Gender.java / BmiCategory.java
│   └── dto/                        # API istek/yanıt modelleri
├── dao/
│   ├── GenericRepository.java      # Genel CRUD arayüzü (Interface)
│   ├── MemberDAO.java              # Saf JDBC PreparedStatement/ResultSet işlemleri
│   ├── TrainerDAO.java
│   └── WorkoutProgramDAO.java
├── service/
│   ├── TrainerAssignmentService.java     # İş yükü dengeli otomatik antrenör atama
│   ├── ProgramRecommendationService.java # VKİ hesabı & program/beslenme önerisi
│   ├── MemberService.java
│   ├── TrainerService.java
│   └── DashboardService.java
└── controller/
    ├── DashboardController.java
    ├── MemberController.java
    ├── TrainerController.java
    ├── ProgramController.java
    ├── DatabaseController.java
    └── GlobalExceptionHandler.java

src/main/resources/
├── application.properties          # MySQL bağlantı bilgileri
└── static/
    ├── index.html                  # Tek sayfa modern arayüz
    ├── style.css                   # Koyu tema (Dark Mode) responsive stiller
    └── app.js                      # Vanilla JavaScript uygulama mantığı
```

---

## MySQL Şifresi ve Bağlantı Ayarları Nereye Girilir?

### 1. Dosya Üzerinden (Kalıcı Varsayılan Ayar)
`src/main/resources/application.properties` dosyasını açıp aşağıdaki satırları kendi MySQL bilgilerinize göre düzenleyin:

```properties
db.url=jdbc:mysql://localhost:3306/gym_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
db.username=root
db.password=YOUR_MYSQL_PASSWORD
```

### 2. Web Arayüzü Üzerinden (Canlı Güncelleme)
Uygulama açıldığında MySQL bağlantısı kurulamazsa **"Veritabanı Bağlantı Ayarları"** penceresi otomatik olarak açılır. Ayrıca sol menüdeki **Veritabanı Ayarları** sekmesinden de dilediğiniz zaman Host, Port, `root` ve şifre bilgilerini test edip kaydedebilirsiniz. (Kaydedilen özel ayarlar proje kökündeki `gym-db-config.properties` dosyasında saklanır.)

---

## Kurulum ve Çalıştırma

### Gereksinimler
- **Java JDK 17+** (JDK 17, 21 veya 27 uyumludur)
- **MySQL 8.0+** (yerel makinede çalışır durumda)
- **Maven** (sisteminizde kurulu değilse proje içindeki `.\mvnw.cmd` otomatik olarak Apache Maven'ı indirip kullanır)

### 1. Projeyi Derleme
Proje klasöründe terminal açıp şu komutu çalıştırın:

```powershell
# Sistemde Maven kuruluysa:
mvn clean compile

# Sistemde Maven kurulu değilse (dahili Maven Wrapper ile):
.\mvnw.cmd clean compile
```

### 2. Uygulamayı Başlatma
```powershell
# Sistemde Maven kuruluysa:
mvn spring-boot:run

# Veya Maven Wrapper ile:
.\mvnw.cmd spring-boot:run
```

### 3. Web Arayüzüne Erişim
Uygulama başladıktan sonra tarayıcınızdan şu adrese gidin:

👉 **http://localhost:8080**
