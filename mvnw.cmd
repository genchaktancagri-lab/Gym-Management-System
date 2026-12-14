@echo off
setlocal enabledelayedexpansion

set "PROJECT_DIR=%~dp0"
set "WRAPPER_PROPS=%PROJECT_DIR%.mvn\wrapper\maven-wrapper.properties"

if not exist "%WRAPPER_PROPS%" (
  echo [ERROR] maven-wrapper.properties not found at "%WRAPPER_PROPS%"
  exit /b 1
)

if not defined JAVA_HOME (
  for /d %%D in ("C:\Program Files\Java\jdk*") do (
    if exist "%%D\bin\javac.exe" set "JAVA_HOME=%%D"
  )
)

rem Java 24+/27 uzerinde Maven 3.9.x kaynakli native-access / Unsafe uyarilarini sustur
set "MAVEN_OPTS=%MAVEN_OPTS% --enable-native-access=ALL-UNNAMED --enable-final-field-mutation=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow"

for /f "usebackq tokens=1,* delims==" %%A in ("%WRAPPER_PROPS%") do (
  if "%%A"=="distributionUrl" set "DIST_URL=%%B"
)

if not defined DIST_URL (
  echo [ERROR] distributionUrl not defined in maven-wrapper.properties
  exit /b 1
)

set "MAVEN_VERSION=3.9.9"
set "MVN_HOME=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%"
set "MVN_CMD=%MVN_HOME%\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd"

if not exist "%MVN_CMD%" (
  echo [mvnw] Downloading Apache Maven %MAVEN_VERSION%...
  powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$ErrorActionPreference = 'Stop';" ^
    "$dest = '%MVN_HOME%';" ^
    "New-Item -ItemType Directory -Force -Path $dest | Out-Null;" ^
    "$zip = Join-Path $dest 'apache-maven.zip';" ^
    "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12;" ^
    "Invoke-WebRequest -Uri '%DIST_URL%' -OutFile $zip;" ^
    "Expand-Archive -Path $zip -DestinationPath $dest -Force;" ^
    "Remove-Item $zip -Force;"
  if errorlevel 1 (
    echo [ERROR] Failed to download Apache Maven from %DIST_URL%
    exit /b 1
  )
)

call "%MVN_CMD%" %*
exit /b %ERRORLEVEL%
