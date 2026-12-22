@echo off
rem Maven Wrapper for Windows: mvnw.cmd spring-boot:run
setlocal
set "MVN="
for /f "usebackq delims=" %%M in (`powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\get-maven.ps1"`) do set "MVN=%%M"
if not defined MVN (
  echo Maven download failed
  exit /b 1
)
call "%MVN%" -f "%~dp0pom.xml" %*
