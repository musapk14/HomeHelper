@echo off
REM HomeHelper JavaFX Application Launcher
REM This batch file compiles and runs the HomeHelper project

cd /d %~dp0

REM Compile the project
echo Compiling HomeHelper...
if not exist bin mkdir bin
javac --module-path "lib\openjfx-24-sdk\javafx-sdk-24.0.2\lib" --add-modules javafx.controls,javafx.fxml -cp "lib\mysql-connector-j-9.6.0.jar" -d bin src\db\*.java src\model\*.java src\dao\*.java src\engine\*.java src\ui\*.java src\ui\views\*.java

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Compilation failed!
    pause
    exit /b 1
)

REM Run the JavaFX application
echo.
echo Starting HomeHelper JavaFX Application...
echo.
java --module-path "lib\openjfx-24-sdk\javafx-sdk-24.0.2\lib" --add-modules javafx.controls,javafx.fxml -cp "bin;lib\mysql-connector-j-9.6.0.jar" ui.App

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Application exited with an error.
    pause
)
