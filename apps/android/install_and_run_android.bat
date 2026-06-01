@echo off
setlocal
cd /d "%~dp0"

set "ADB=D:\Android\Sdk\platform-tools\adb.exe"
if not exist "%ADB%" set "ADB=adb"
set "APK=%CD%\app\build\outputs\apk\debug\app-debug.apk"

if not exist "%APK%" (
  call "%CD%\build_android_debug.bat"
  if errorlevel 1 exit /b 1
)

echo Checking connected Android devices...
for /f "skip=1 tokens=1,2" %%A in ('"%ADB%" devices') do (
  if "%%B"=="device" (
    set "DEVICE=%%A"
    goto :found_device
  )
)

echo.
echo No authorized Android device found.
echo Enable USB debugging, connect the phone, accept the RSA prompt, then run this script again.
exit /b 1

:found_device
echo Installing on %DEVICE%...
"%ADB%" -s "%DEVICE%" install -r -d "%APK%"
if errorlevel 1 exit /b 1

echo Launching CardioConsult...
"%ADB%" -s "%DEVICE%" shell am start -n com.cardioconsult/com.cardioconsult.MainActivity
if errorlevel 1 exit /b 1

echo.
echo CardioConsult is running on %DEVICE%.
endlocal
