@echo off
setlocal
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0share-public.ps1" %*
pause
endlocal
