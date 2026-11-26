@echo off
where mvn >nul 2>nul
if errorlevel 1 (
  echo Maven was not found. Import this project into Eclipse/STS as an Existing Maven Project,
  echo or install Maven and add it to PATH.
  pause
  exit /b 1
)
mvn spring-boot:run
