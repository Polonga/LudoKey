@echo off
chcp 65001 > nul
title LudoKey - Arranque

echo =======================================================
echo      LUDOKEY - INICIANDO APLICACIÓN
echo =======================================================
echo.

:: Si JAVA_HOME no está definido, usa el JDK más reciente de C:\Program Files\Java
if not defined JAVA_HOME (
    for /d %%D in ("C:\Program Files\Java\jdk-*") do set "JAVA_HOME=%%~fD"
)

:: Localizar ejecutable de Maven (primero en el PATH)
set "MVN_CMD=mvn"
where mvn >nul 2>&1
if %ERRORLEVEL% neq 0 (
    if exist "%USERPROFILE%\tools\apache-maven-3.9.16\bin\mvn.cmd" (
        set "MVN_CMD=%USERPROFILE%\tools\apache-maven-3.9.16\bin\mvn.cmd"
    ) else (
        echo [ERROR] No se encuentra Maven. Instálalo y añade su carpeta bin al PATH.
        pause
        exit /b 1
    )
)

echo Usando ejecutable: %MVN_CMD%
echo Compilando y arrancando interfaz gráfica JavaFX...
echo.

call "%MVN_CMD%" javafx:run

if %ERRORLEVEL% neq 0 (
    echo.
    echo [AVISO] Si es la primera vez que ejecutas, asegúrate de tener conexión a Internet
    echo para que Maven descargue las librerías en la carpeta .m2.
    echo También puedes abrir el proyecto en VS Code / Antigravity IDE y pulsar F5.
    echo.
    pause
)
