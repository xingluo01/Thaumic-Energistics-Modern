@echo off
setlocal
cd /d "%~dp0"

rem Re-read GRADLE_USER_HOME from the registry. A long-running parent process
rem (bot runner, explorer, IDE) can hand this script a stale value that points
rem at an old Gradle home, so drop the inherited value first: otherwise the
rem HKLM fallback below never runs and the stale value wins.
set "GRADLE_USER_HOME="
for /f "tokens=2,*" %%A in ('reg query "HKCU\Environment" /v GRADLE_USER_HOME 2^>nul ^| findstr /i "REG_"') do set "GRADLE_USER_HOME=%%B"
if not defined GRADLE_USER_HOME for /f "tokens=2,*" %%A in ('reg query "HKLM\SYSTEM\CurrentControlSet\Control\Session Manager\Environment" /v GRADLE_USER_HOME 2^>nul ^| findstr /i "REG_"') do set "GRADLE_USER_HOME=%%B"

rem Windows dev client launcher. Kept in the repo: no machine-specific paths here.
rem Machine-specific arguments belong in docs/local/DEV_ENV.local.md.
rem Keep this file ASCII-only: cmd parses bat files with the active OEM code page.

call gradlew.bat runClient --console=plain %*
set "EXITCODE=%ERRORLEVEL%"

if not "%EXITCODE%"=="0" (
    echo.
    echo runClient failed with exit code %EXITCODE%.
    pause
)

exit /b %EXITCODE%
