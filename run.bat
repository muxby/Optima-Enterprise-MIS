@echo off
rem Starts Optima (downloads Maven and the libraries on the first run)
call "%~dp0mvnw.cmd" -q javafx:run
if errorlevel 1 pause
