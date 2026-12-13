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
    echo ========================================================
    echo   Instalador de Espanol para Severed Chains
    echo ========================================================
    echo.
    echo Arrastra aqui la carpeta donde tienes Severed Chains
    echo ^(por ejemplo: C:\Juegos\Severed_Chains_Windows^) y pulsa Enter:
    set /p "TARGET=> "
  )
)

set "TARGET=%TARGET:"=%"
if "%TARGET:~-1%"=="\" set "TARGET=%TARGET:~0,-1%"

if not exist "%TARGET%\jdk25\bin\javac.exe" (
  echo [ERROR] No se encontro "%TARGET%\jdk25\bin\javac.exe".
  echo Asegurate de haber ejecutado launch.bat al menos una vez para descargar Java 25.
  pause
  exit /b 1
)

if not exist "%TARGET%\libs" (
  echo [ERROR] No se encontro la carpeta "%TARGET%\libs".
  pause
  exit /b 1
)

set "GAME_JAR="
for %%F in ("%TARGET%\lod-game-*.jar") do (
  set "FNAME=%%~nxF"
  echo !FNAME! | findstr /I /C:"-sources.jar" >nul
  if errorlevel 1 (
    set "GAME_JAR=%%~fF"
  )
)

if "%GAME_JAR%"=="" (
  echo [ERROR] No se encontro lod-game-*.jar en "%TARGET%".
  pause
  exit /b 1
)

echo.
echo Carpeta destino: "%TARGET%"
echo JAR del juego:   "%GAME_JAR%"
echo.

echo [1/4] Copiando archivos de idioma...
if not exist "%TARGET%\lang" mkdir "%TARGET%\lang"
copy /Y "%SRC_DIR%\lang\*.es.lang" "%TARGET%\lang\" >nul || goto :COPY_ERR
copy /Y "%SRC_DIR%\lang\dialogues.es.tsv" "%TARGET%\lang\" >nul || goto :COPY_ERR

echo [2/4] Instalando menu principal en espanol...
if exist "%TARGET%\gfx\ui\title_menu.png" (
  if not exist "%TARGET%\gfx\ui\title_menu.en.png" (
    copy /Y "%TARGET%\gfx\ui\title_menu.png" "%TARGET%\gfx\ui\title_menu.en.png" >nul
  )
)
if not exist "%TARGET%\gfx\ui" mkdir "%TARGET%\gfx\ui"
copy /Y "%SRC_DIR%\gfx\ui\title_menu.png" "%TARGET%\gfx\ui\title_menu.png" >nul || goto :COPY_ERR

echo [3/4] Creando respaldo del JAR original...
if not exist "%GAME_JAR%.bak" (
  copy /Y "%GAME_JAR%" "%GAME_JAR%.bak" >nul || goto :COPY_ERR
)

echo [4/4] Compilando y aplicando parche LodString.class...
set "TMP_CLS=%TEMP%\sc_es_patch_%RANDOM%"
mkdir "%TMP_CLS%" >nul 2>&1

"%TARGET%\jdk25\bin\javac.exe" -encoding UTF-8 -cp "%GAME_JAR%;%TARGET%\libs\*" -d "%TMP_CLS%" "%SRC_DIR%\patch\LodString.java"
if errorlevel 1 (
  rmdir /S /Q "%TMP_CLS%" >nul 2>&1
  echo [ERROR] Fallo la compilacion de LodString.java.
  pause
  exit /b 1
)

"%TARGET%\jdk25\bin\jar.exe" uf "%GAME_JAR%" -C "%TMP_CLS%" "legend/game/types/LodString.class"
if errorlevel 1 (
  rmdir /S /Q "%TMP_CLS%" >nul 2>&1
  echo.
  echo [ERROR] No se pudo actualizar el JAR.
  echo Si Severed Chains esta abierto, cierralo primero y vuelve a intentar.
  pause
  exit /b 1
)

rmdir /S /Q "%TMP_CLS%" >nul 2>&1

echo.
echo ========================================================
echo   Traduccion al espanol instalada correctamente!
echo ========================================================
echo.
echo Siguiente paso dentro del juego:
echo   Ve a Options ^> User Interface ^> Language y elige "espanol".
echo.
pause
exit /b 0

:COPY_ERR
echo [ERROR] No se pudieron copiar los archivos. Verifica permisos o cierra el juego.
pause
exit /b 1
