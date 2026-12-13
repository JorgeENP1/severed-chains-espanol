@echo off
setlocal enabledelayedexpansion
chcp 65001 >nul

set "SRC_DIR=%~dp0"
if "%SRC_DIR:~-1%"=="\" set "SRC_DIR=%SRC_DIR:~0,-1%"

set "TARGET=%~1"
if "%TARGET%"=="" (
  if exist ".\jdk25\bin\javac.exe" (
    set "TARGET=%CD%"
  ) else if exist "%SRC_DIR%\..\jdk25\bin\javac.exe" (
    for %%I in ("%SRC_DIR%\..") do set "TARGET=%%~fI"
  ) else (
    echo Arrastra aqui la carpeta de Severed Chains y pulsa Enter:
    set /p "TARGET=> "
  )
)

set "TARGET=%TARGET:"=%"
if "%TARGET:~-1%"=="\" set "TARGET=%TARGET:~0,-1%"

for %%F in ("%TARGET%\lod-game-*.jar") do (
  set "FNAME=%%~nxF"
  echo !FNAME! | findstr /I /C:"-sources.jar" >nul
  if errorlevel 1 (
    if exist "%%~fF.bak" (
      echo Restaurando %%~nxF desde respaldo...
      copy /Y "%%~fF.bak" "%%~fF" >nul
    )
  )
)

if exist "%TARGET%\gfx\ui\title_menu.en.png" (
  echo Restaurando title_menu.png original...
  copy /Y "%TARGET%\gfx\ui\title_menu.en.png" "%TARGET%\gfx\ui\title_menu.png" >nul
)

del /Q "%TARGET%\lang\*.es.lang" >nul 2>&1
del /Q "%TARGET%\lang\dialogues.es.tsv" >nul 2>&1

echo.
echo Traduccion al espanol desinstalada.
pause
exit /b 0
