@echo off
REM =====================================================================
REM  Zhikang Cloud - Windows one-click launcher
REM  Order: MySQL check -^> AI service -^> Backend -^> Frontend
REM  Ports and DB settings come from the project root .env (see .env.example)
REM
REM  KEEP THIS FILE ASCII-ONLY AND CRLF.
REM  cmd.exe parses batch files byte by byte with the current console code
REM  page. UTF-8 Chinese text or LF-only line endings make it split lines in
REM  the wrong place, so blocks such as "if ... ( ... ) else ( ... )" break
REM  and you see errors like:
REM      'else' is not recognized as an internal or external command
REM      'hiking_cloud' is not recognized ...
REM  Those are parser errors, not program errors. Do not save this file as
REM  UTF-8 with Chinese text, and do not convert it to LF.
REM =====================================================================
setlocal enabledelayedexpansion
set "FAILED=0"
set "SCRIPT_DIR=%~dp0"
set "LOGS=%SCRIPT_DIR%logs"
if not exist "%LOGS%" mkdir "%LOGS%" >nul 2>nul

cd /d "%SCRIPT_DIR%.."
if errorlevel 1 goto :no_root
set "ROOT=%CD%"

echo =====================================================================
echo  Zhikang Cloud launcher
echo  Project root : %ROOT%
echo  Logs         : %LOGS%
echo =====================================================================

REM ---------- config ----------
REM Project root .env is the single source of local config (template: .env.example)
if not exist "%ROOT%\.env" goto :env_missing
for /f "usebackq tokens=1,* delims==" %%A in ("%ROOT%\.env") do (
  if /i "%%A"=="DB_HOST" set "DB_HOST=%%B"
  if /i "%%A"=="DB_PORT" set "DB_PORT=%%B"
  if /i "%%A"=="DB_NAME" set "DB_NAME=%%B"
  if /i "%%A"=="DB_USER" set "DB_USER=%%B"
  if /i "%%A"=="DB_PASSWORD" set "DB_PASSWORD=%%B"
  if /i "%%A"=="SERVER_PORT" set "SERVER_PORT=%%B"
  if /i "%%A"=="AI_PORT" set "AI_PORT=%%B"
  if /i "%%A"=="FRONTEND_PORT" set "FRONTEND_PORT=%%B"
  if /i "%%A"=="AI_BASE_URL" set "AI_BASE_URL=%%B"
)
if not defined DB_PASSWORD goto :dbpass_missing
if not defined DB_HOST set "DB_HOST=localhost"
if not defined DB_PORT set "DB_PORT=3306"
if not defined DB_NAME set "DB_NAME=zhikang_cloud"
if not defined DB_USER set "DB_USER=root"
if not defined SERVER_PORT set "SERVER_PORT=8080"
if not defined AI_PORT set "AI_PORT=8000"
if not defined FRONTEND_PORT set "FRONTEND_PORT=5173"
if not defined AI_BASE_URL set "AI_BASE_URL=http://localhost:%AI_PORT%"
call :check_port DB_PORT
call :check_port SERVER_PORT
call :check_port AI_PORT
call :check_port FRONTEND_PORT
if "!FAILED!"=="1" goto :summary
set "DB_PASS=%ZHIKANG_DB_PASS%"
if not defined DB_PASS set "DB_PASS=%DB_PASSWORD%"
REM Backend reads DB_PASSWORD from the environment, keep both in sync
if not defined DB_PASSWORD set "DB_PASSWORD=%DB_PASS%"
echo [INFO] DB      %DB_USER%@%DB_HOST%:%DB_PORT%/%DB_NAME% (password from .env)
echo [INFO] Ports   frontend %FRONTEND_PORT% / backend %SERVER_PORT% / AI %AI_PORT%
goto :config_done

:env_missing
echo [FAIL] Missing "%ROOT%\.env"
echo        Create it once from the template:
echo          copy .env.example .env
set "FAILED=1"
goto :summary

:dbpass_missing
echo [FAIL] DB_PASSWORD is not set in "%ROOT%\.env"
echo        Add one line: DB_PASSWORD=your_mysql_root_password
set "FAILED=1"
goto :summary

:config_done

REM ---------- 1/4 MySQL ----------
echo.
echo [1/4] Checking MySQL ...
set "MYSQL="
if defined ZHIKANG_MYSQL if exist "%ZHIKANG_MYSQL%" set "MYSQL=%ZHIKANG_MYSQL%"
if not defined MYSQL call :find_in_path
if not defined MYSQL call :find_mysql
if not defined MYSQL goto :db_noclient

REM DB credentials were loaded from .env above.

"%MYSQL%" -h%DB_HOST% -P%DB_PORT% -u%DB_USER% -p%DB_PASS% --default-character-set=utf8mb4 -e "USE %DB_NAME%; SELECT COUNT(*) AS emp FROM employee;" >"%LOGS%\db-check.log" 2>&1
if errorlevel 1 goto :db_failed
echo [ OK ] Database %DB_NAME% is reachable on %DB_HOST%:%DB_PORT%.
goto :db_done

:db_noclient
echo [WARN] mysql.exe was not found in PATH or in the usual install folders.
echo        Database check skipped. If the backend later fails with
echo        "Access denied" or "Communications link failure", start the MySQL
echo        service and run sql\01_schema.sql and sql\02_data.sql by hand.
set "FAILED=1"
goto :db_done

:db_failed
echo [WARN] Database check FAILED. mysql.exe reported:
echo ----------------------------------------------------------------
type "%LOGS%\db-check.log"
echo ----------------------------------------------------------------
echo        Usual causes:
echo          - MySQL service is not running on %DB_HOST%:%DB_PORT%
echo          - DB_USER / DB_PASSWORD in .env do not match (or set ZHIKANG_DB_PASS)
echo          - database %DB_NAME% has not been imported yet
echo.
echo        Import sql\01_schema.sql and sql\02_data.sql now?
echo        WARNING: 01_schema.sql begins with DROP DATABASE zhikang_cloud,
echo                 so importing DELETES the existing data of that database.
choice /c YN /n /m "        Import now? [Y = yes / N = no] "
if errorlevel 2 goto :db_skip_import
echo        Importing ...
"%MYSQL%" -h%DB_HOST% -P%DB_PORT% -u%DB_USER% -p%DB_PASS% --default-character-set=utf8mb4 < sql\01_schema.sql >>"%LOGS%\db-import.log" 2>&1
if errorlevel 1 goto :db_import_failed
"%MYSQL%" -h%DB_HOST% -P%DB_PORT% -u%DB_USER% -p%DB_PASS% --default-character-set=utf8mb4 < sql\02_data.sql >>"%LOGS%\db-import.log" 2>&1
if errorlevel 1 goto :db_import_failed
echo [ OK ] SQL imported.
goto :db_done

:db_import_failed
echo [FAIL] SQL import failed. Details:
type "%LOGS%\db-import.log"
set "FAILED=1"
goto :db_done

:db_skip_import
echo [WARN] Import skipped. The backend will probably fail to start without data.
set "FAILED=1"
:db_done

REM ---------- 2/4 AI service ----------
echo.
echo [2/4] Starting AI service (port %AI_PORT%) ...
call :port_busy %AI_PORT%
if "!PORT_BUSY!"=="1" goto :ai_skip

set "PY=%ROOT%\ai-service\.venv\Scripts\python.exe"
if not exist "!PY!" goto :ai_novenv

"!PY!" -c "import fastapi, uvicorn" >nul 2>nul
if errorlevel 1 goto :ai_install
goto :ai_launch

:ai_install
echo [WARN] fastapi/uvicorn are missing in .venv. Installing from Aliyun mirror ...
pushd "%ROOT%\ai-service"
.venv\Scripts\python.exe -m pip install --no-cache-dir -i https://mirrors.aliyun.com/pypi/simple/ -r requirements.txt
set "PIPRC=!errorlevel!"
popd
if not "!PIPRC!"=="0" goto :ai_deperr
echo [ OK ] Dependencies installed.
goto :ai_launch

:ai_deperr
echo [FAIL] pip install failed - see the output above.
echo        If it contains "pydantic-core" build errors, the Python version is
echo        too new: build the venv with Python 3.9 - 3.12 instead.
set "FAILED=1"
goto :ai_done

:ai_launch
start "zhikang-ai" /D "%ROOT%\ai-service" cmd /k .venv\Scripts\python.exe -m uvicorn main:app --host 127.0.0.1 --port %AI_PORT%
echo [INFO] AI window opened. It stays open on purpose so errors stay visible.
goto :ai_done

:ai_novenv
echo [FAIL] Missing virtualenv: ai-service\.venv\Scripts\python.exe
echo        Create it once with:
echo          cd ai-service
echo          python -m venv .venv
echo          .venv\Scripts\python.exe -m pip install -r requirements.txt -i https://mirrors.aliyun.com/pypi/simple/
set "FAILED=1"
goto :ai_done

:ai_skip
echo [SKIP] Port %AI_PORT% is already in use, AI service not started again.
:ai_done

REM ---------- 3/4 Backend ----------
echo.
echo [3/4] Starting backend (port %SERVER_PORT%) ...
call :port_busy %SERVER_PORT%
if "!PORT_BUSY!"=="1" goto :be_skip

where java >nul 2>nul
if errorlevel 1 goto :be_nojava

if exist "%ROOT%\backend\target\zhikang-backend-1.0.0.jar" goto :be_launch
echo [INFO] Jar not found, running Maven package (the first run can take minutes) ...
where mvn >nul 2>nul
if errorlevel 1 goto :be_nomvn
pushd "%ROOT%\backend"
call mvn -B -DskipTests package
set "MVNRC=!errorlevel!"
popd
if not "!MVNRC!"=="0" goto :be_buildfail
if not exist "%ROOT%\backend\target\zhikang-backend-1.0.0.jar" goto :be_buildfail

:be_launch
start "zhikang-backend" /D "%ROOT%\backend" cmd /k java -jar target\zhikang-backend-1.0.0.jar --server.port=%SERVER_PORT%
echo [INFO] Backend window opened. It stays open on purpose so errors stay visible.
goto :be_done

:be_nojava
echo [FAIL] java.exe not found in PATH. Install JDK 17 and add its bin folder to PATH.
set "FAILED=1"
goto :be_done

:be_nomvn
echo [FAIL] mvn not found in PATH and no jar to run.
echo        Either install Maven, or build the jar once with:
echo          cd backend
echo          mvn -DskipTests package
set "FAILED=1"
goto :be_done

:be_buildfail
echo [FAIL] Maven build failed - see the output above.
echo        Check that the Aliyun mirror is reachable and that JAVA_HOME is JDK 17.
set "FAILED=1"
goto :be_done

:be_skip
echo [SKIP] Port %SERVER_PORT% is already in use, backend not started again.
:be_done

REM ---------- 4/4 Frontend ----------
echo.
echo [4/4] Starting frontend (port %FRONTEND_PORT%) ...
call :port_busy %FRONTEND_PORT%
if "!PORT_BUSY!"=="1" goto :fe_skip

where npm >nul 2>nul
if errorlevel 1 goto :fe_nonpm

if exist "%ROOT%\frontend\node_modules" goto :fe_launch
echo [INFO] node_modules not found, running npm install ...
pushd "%ROOT%\frontend"
call npm install
set "NPMRC=!errorlevel!"
popd
if not "!NPMRC!"=="0" goto :fe_installfail

:fe_launch
REM vite.config.js reads FRONTEND_PORT and VITE_API_TARGET from the environment
set "VITE_API_TARGET=http://localhost:%SERVER_PORT%"
start "zhikang-frontend" /D "%ROOT%\frontend" cmd /k npm run dev
echo [INFO] Frontend window opened. It stays open on purpose so errors stay visible.
goto :fe_done

:fe_nonpm
echo [FAIL] npm not found in PATH. Install Node.js 18 or newer.
set "FAILED=1"
goto :fe_done

:fe_installfail
echo [FAIL] npm install failed - see the output above.
echo        Check that the npm registry is reachable, then run it again.
set "FAILED=1"
goto :fe_done

:fe_skip
echo [SKIP] Port %FRONTEND_PORT% is already in use, frontend not started again.
:fe_done

REM ---------- wait and verify ----------
echo.
echo Waiting for the services to open their ports (max 60s each) ...
call :wait_port %AI_PORT% 60 "AI service"
call :wait_port %SERVER_PORT% 60 "Backend"
call :wait_port %FRONTEND_PORT% 60 "Frontend"

echo.
echo Checking HTTP endpoints ...
where curl >nul 2>nul
if errorlevel 1 goto :no_curl
call :check_http "http://127.0.0.1:%AI_PORT%/ai/health" "AI /ai/health"
call :check_http "http://127.0.0.1:%SERVER_PORT%/api/common/health" "Backend /api/common/health"
call :check_http "http://127.0.0.1:%FRONTEND_PORT%/" "Frontend /"
goto :summary

:no_curl
echo [WARN] curl not found, HTTP check skipped. Open the URLs below manually.

:summary
echo.
echo =====================================================================
if "!FAILED!"=="1" goto :summary_fail
echo  All services are up.
goto :summary_urls

:summary_fail
echo  Launch finished WITH PROBLEMS - read the [WARN] and [FAIL] lines above.
:summary_urls
echo =====================================================================
echo    Frontend  http://localhost:%FRONTEND_PORT%
echo    Backend   http://localhost:%SERVER_PORT%
echo    AI        http://localhost:%AI_PORT%/ai/health
echo =====================================================================
echo  The three service windows keep running. Closing one stops that service.
echo  Press any key to close THIS window only.
pause >nul
exit /b 0

REM =====================================================================
REM  Subroutines
REM =====================================================================

:port_busy
REM Sets PORT_BUSY=1 when something is listening on the given port.
set "PORT_BUSY=0"
for /f "tokens=*" %%L in ('netstat -ano ^| findstr /c:":%~1 " ^| findstr /i "LISTENING"') do set "PORT_BUSY=1"
exit /b 0

:check_port
REM check_port NAME  -- fail fast when a port value is not a number in 1-65535
set "CP_NAME=%~1"
call set "CP_VAL=%%%CP_NAME%%%"
set "CP_OK=1"
for /f "delims=0change_me9" %%X in ("!CP_VAL!") do set "CP_OK=0"
if "!CP_OK!"=="1" if !CP_VAL! GEQ 1 if !CP_VAL! LEQ 65535 exit /b 0
echo [FAIL] %CP_NAME%=!CP_VAL! is not a valid port (expected 1-65535)
set "FAILED=1"
exit /b 1

:wait_port
REM wait_port PORT TIMEOUT_SECONDS NAME
set "WP_PORT=%~1"
set "WP_MAX=%~2"
set "WP_NAME=%~3"
set /a WP_N=0
:wp_loop
call :port_busy %WP_PORT%
if "!PORT_BUSY!"=="1" goto :wp_ok
set /a WP_N+=1
if !WP_N! GEQ %WP_MAX% goto :wp_fail
ping -n 2 127.0.0.1 >nul 2>nul
goto :wp_loop

:wp_ok
echo [ OK ] %WP_NAME% is listening on port %WP_PORT%.
exit /b 0

:wp_fail
echo [FAIL] %WP_NAME% did not open port %WP_PORT% within %WP_MAX%s.
echo        Read the "%WP_NAME%" window, or the logs in %LOGS%.
set "FAILED=1"
exit /b 1

:check_http
REM check_http URL LABEL
curl -s -m 5 -o nul "%~1"
if errorlevel 1 goto :http_bad
echo [ OK ] %~2 answered.
exit /b 0

:http_bad
echo [WARN] %~2 did not answer yet. The service may still be starting up.
exit /b 0

:find_in_path
where mysql >nul 2>nul
if not errorlevel 1 set "MYSQL=mysql"
exit /b 0

:find_mysql
REM Looks for a mysql client outside PATH (installed by the MSI installer).
if not defined MYSQL if exist "%ProgramFiles%\MySQL\MySQL Server 8.4\bin\mysql.exe" set "MYSQL=%ProgramFiles%\MySQL\MySQL Server 8.4\bin\mysql.exe"
if not defined MYSQL if exist "%ProgramFiles%\MySQL\MySQL Server 8.0\bin\mysql.exe" set "MYSQL=%ProgramFiles%\MySQL\MySQL Server 8.0\bin\mysql.exe"
if not defined MYSQL if exist "D:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" set "MYSQL=D:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
if not defined MYSQL if exist "D:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" set "MYSQL=D:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe"
exit /b 0

:no_root
echo [FAIL] Cannot enter the project folder: %SCRIPT_DIR%..
echo        Keep this script inside the project: zhikang-cloud\scripts\start-all.bat
pause
exit /b 1
