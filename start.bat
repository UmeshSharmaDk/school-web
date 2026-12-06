@echo off
title School Website - close this window to stop the server
cd /d "%~dp0"
where node >nul 2>nul || (echo Node.js is not installed. Get it from https://nodejs.org then run this again. & pause & exit /b)
if not exist .env copy env.example .env >nul
start "" cmd /c "timeout /t 2 >nul & start http://localhost:3000"
node server.js
pause
