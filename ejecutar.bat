@echo off
chcp 65001 > nul
title Game License Manager - Arranque

echo =======================================================
echo      GAME LICENSE MANAGER - INICIANDO APLICACIÓN
echo =======================================================
echo.

:: Configurar JAVA_HOME si no existe
if not defined JAVA_HOME (
    if exist "C:\Program Files\Java\jdk-27" (
        set "JAVA_HOME=C:\Program Files\Java\jdk-27"
    )
)

:: Localizar ejecutable de Maven
set "MVN_CMD=mvn"
where mvn >nul 2>&1
if %ERRORLEVEL% neq 0 (
    if exist "C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" (
        set "MVN_CMD=C:\Program Files\JetBrains\IntelliJ IDEA 2026.2.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd"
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
    echo También puedes abrir el proyecto en VS Code y pulsar F5 en Launcher.java.
    echo.
    pause
)
