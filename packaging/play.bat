@echo off
rem Deep Signal launcher (Windows). Double-click this file.
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
  echo Deep Signal needs a Java JDK, version 17 or newer ^(it compiles your code while you play^).
  echo A plain Java runtime ^(JRE^) is not enough: the 'javac' command must be available.
  echo.
  echo Install Temurin JDK 21 from https://adoptium.net
  echo During setup, tick "Add to PATH" and "Set JAVA_HOME". Then double-click play.bat again.
  echo.
  pause
  exit /b 1
)

java -jar DeepSignal.jar %*
if errorlevel 1 pause
