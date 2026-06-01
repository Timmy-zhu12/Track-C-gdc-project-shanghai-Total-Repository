@echo off
setlocal
cd /d "%~dp0"
call ".\gradlew.bat" :app:assembleDebug --console=plain
if errorlevel 1 (
  echo.
  echo Build failed.
  exit /b 1
)
echo.
echo APK ready:
echo %CD%\app\build\outputs\apk\debug\app-debug.apk
endlocal
