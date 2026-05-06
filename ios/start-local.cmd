@echo off
cd /d "%~dp0"
start "Forest Checklist iOS Server" node server.js 4175
start "" http://127.0.0.1:4175/
