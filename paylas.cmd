@echo off
setlocal

set "PROJECT_DIR=%~dp0"
set "TOOLS_DIR=%PROJECT_DIR%tools"
set "CF_EXE=%TOOLS_DIR%\cloudflared.exe"
set "JAR_FILE=%PROJECT_DIR%target\gym-management-system-1.0.0.jar"

set "JAVA_EXE=java.exe"
if defined JAVA_HOME (
  if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
) else (
  for /d %%D in ("C:\Program Files\Java\jdk*") do (
    if exist "%%D\bin\java.exe" set "JAVA_EXE=%%D\bin\java.exe"
  )
)

echo ============================================================================
echo   PulseFit Pro - Dis Erisim ve Paylasilabilir HTTPS Link Baslatici
echo ============================================================================
echo.

if not exist "%JAR_FILE%" (
  echo [1/3] Uygulama paketi olusturuluyor...
  call "%PROJECT_DIR%mvnw.cmd" package -DskipTests
  if errorlevel 1 (
    echo [HATA] Derleme basarisiz oldu.
    pause
    exit /b 1
  )
)

rem 8080 portu acik degilse Spring Boot sunucusunu arka planda baslat
powershell -NoProfile -Command "try { $r = Invoke-WebRequest -Uri 'http://localhost:8080/api/db/status' -UseBasicParsing -TimeoutSec 2; exit 0 } catch { exit 1 }"
if errorlevel 1 (
  echo [1/3] Spring Boot sunucusu port 8080 uzerinde baslatiliyor...
  start "PulseFit Pro Server" /MIN "%JAVA_EXE%" -jar "%JAR_FILE%"
  echo     Sunucunun hazir olmasi bekleniyor...
  powershell -NoProfile -Command "for($i=0;$i -lt 30;$i++){ Start-Sleep -Milliseconds 500; try { $r = Invoke-WebRequest -Uri 'http://localhost:8080/api/db/status' -UseBasicParsing -TimeoutSec 2; if($r.StatusCode -eq 200){ exit 0 } } catch {} }; exit 1"
  if errorlevel 1 (
    echo [HATA] Sunucu 8080 portunda baslatilamadi.
    pause
    exit /b 1
  )
  echo     Sunucu hazir: http://localhost:8080
) else (
  echo [1/3] Spring Boot sunucusu zaten port 8080 uzerinde calisiyor.
)

if not exist "%CF_EXE%" (
  echo [2/3] Cloudflare Tunnel ^(cloudflared.exe^) indiriliyor..
  powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$ErrorActionPreference='Stop';" ^
    "New-Item -ItemType Directory -Force -Path '%TOOLS_DIR%' | Out-Null;" ^
    "[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12;" ^
    "Invoke-WebRequest -Uri 'https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe' -OutFile '%CF_EXE%';"
  if errorlevel 1 (
    echo [HATA] cloudflared indirilemedi. Internet baglantinizi kontrol edin.
    pause
    exit /b 1
  )
) else (
  echo [2/3] Cloudflare Tunnel hazir.
)

echo.
echo [3/3] Paylasilabilir HTTPS linki olusturuluyor...
echo       Asagida belirecek "https://....trycloudflare.com" linkini
echo       telefonunuza veya arkadasiniza gonderebilirsiniz!
echo       (Bu pencere acik kaldigi surece link aktif kalir; kapatmak icin Ctrl+C)
echo.

"%CF_EXE%" tunnel --url http://localhost:8080 --no-autoupdate
