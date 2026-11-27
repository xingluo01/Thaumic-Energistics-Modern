@echo off
setlocal
cd /d "%~dp0"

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
