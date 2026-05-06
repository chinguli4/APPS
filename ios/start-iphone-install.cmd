@echo off
cd /d "%~dp0"
for /f "delims=" %%I in ('powershell -NoProfile -Command "(Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.IPAddress -ne '127.0.0.1' -and $_.IPAddress -notlike '169.254*' } | Sort-Object InterfaceMetric | Select-Object -First 1 -ExpandProperty IPAddress)"') do set PC_IP=%%I
if "%PC_IP%"=="" set PC_IP=PC-IP
start "Forest Checklist iPhone Server" node server.js 4175 0.0.0.0
timeout /t 1 /nobreak >nul
start "" "http://127.0.0.1:4175/install.html?url=http://%PC_IP%:4175/"
