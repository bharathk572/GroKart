# Private, loopback-only MySQL for the Windows demo. Never touches the system service.
param([switch]$Stop, [switch]$ServerOnly)
$ErrorActionPreference = 'Stop'
$bin = if ($env:MYSQL_BIN) { $env:MYSQL_BIN } else {
    Get-ChildItem "$env:ProgramFiles\MySQL\MySQL Server *\bin\mysqld.exe" |
        Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty DirectoryName
}
if (!$bin -or !(Test-Path "$bin\mysqld.exe")) { throw 'Install MySQL Server 8 or set MYSQL_BIN to its bin folder.' }
$homeDir = Join-Path $env:LOCALAPPDATA 'GroceryStore\mysql-v1'
$port = 33316
$conf = "$homeDir\server.ini"
$admin = "$homeDir\admin.ini"
$init = "$homeDir\bootstrap.sql"
$credentials = "$homeDir\client.ini"

function New-DatabasePassword {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes)
}

function Test-Database {
    $ErrorActionPreference = 'Continue'
    & "$bin\mysql.exe" "--defaults-file=$credentials" -Nse 'SELECT 1' 2>$null | Out-Null
    return ($LASTEXITCODE -eq 0)
}

if ($Stop) {
    if (Test-Path $admin) { & "$bin\mysqladmin.exe" "--defaults-file=$admin" shutdown }
    exit $LASTEXITCODE
}

if (!$ServerOnly) {
    $project = Split-Path -Parent $PSScriptRoot
    $jar = Join-Path $project 'target\grocery-store.jar'
    $build = !(Test-Path $jar) -or !(Test-Path "$project\target\lib\*.jar")
    if (!$build) {
        $packaged = (Get-Item $jar).LastWriteTimeUtc
        $inputs = @(Get-Item "$project\pom.xml") + @(Get-ChildItem "$project\src" -Recurse -File)
        $build = @($inputs | Where-Object { $_.LastWriteTimeUtc -gt $packaged }).Count -gt 0
    }
    if ($build) {
        Write-Host 'Building the store and loading dependencies...'
        & mvn.cmd -B -ntp -f "$project\pom.xml" package
        if ($LASTEXITCODE) { throw 'Maven build failed.' }
    }
}

if (!(Test-Path $homeDir)) {
    New-Item -ItemType Directory -Path $homeDir -Force | Out-Null
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    & icacls.exe $homeDir /inheritance:r /grant:r "*$($sid):(OI)(CI)F" | Out-Null
    if ($LASTEXITCODE) { throw 'Could not secure local data directory.' }
    $rootPassword = New-DatabasePassword
    $appPassword = New-DatabasePassword
    $client = "[client]`nhost=127.0.0.1`nport=$port`nprotocol=tcp`nconnect-timeout=3"
    "$client`nuser=root`npassword=$rootPassword" | Set-Content $admin -Encoding Ascii
    "$client`nuser=grocery_app`npassword=$appPassword`ndatabase=grocery_store" | Set-Content $credentials -Encoding Ascii
    $data = $homeDir.Replace('\','/')
    @"
[mysqld]
datadir="$data/data"
port=$port
bind-address=127.0.0.1
mysqlx=OFF
local-infile=OFF
secure-file-priv=NULL
innodb-buffer-pool-size=64M
max-connections=25
skip-log-bin
log-error="$data/server.log"
"@ | Set-Content $conf -Encoding Ascii
    & "$bin\mysqld.exe" "--defaults-file=$conf" --initialize
    if ($LASTEXITCODE) { throw "MySQL initialization failed. Check $homeDir\server.log" }
    @"
ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPassword';
CREATE DATABASE IF NOT EXISTS grocery_store CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'grocery_app'@'localhost' IDENTIFIED BY '$appPassword';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES ON grocery_store.* TO 'grocery_app'@'localhost';
"@ | Set-Content $init -Encoding Ascii
}

if (!(Test-Path $credentials)) { throw "Incomplete installation in $homeDir" }
if (!(Test-Database)) {
    $options = @("--defaults-file=`"$conf`"")
    if (Test-Path $init) { $options += "--init-file=`"$init`"" }
    $server = Start-Process -FilePath "$bin\mysqld.exe" -ArgumentList $options -WindowStyle Hidden -PassThru
    for ($i=0; $i -lt 45; $i++) {
        if ($server.HasExited) { throw "MySQL stopped. Check port $port and $homeDir\server.log" }
        if (Test-Database) { break }
        Start-Sleep -Seconds 1
    }
    if (!(Test-Database)) { throw "Database unavailable. Check $homeDir\server.log" }
    if (Test-Path $init) { Remove-Item -LiteralPath $init }
}

Write-Host "Local MySQL is ready on 127.0.0.1:$port."
if (!$ServerOnly) {
    $env:GROCERY_DB_PORT = "$port"
    $env:GROCERY_DB_NAME = 'grocery_store'
    $env:GROCERY_DB_USER = 'grocery_app'
    $env:GROCERY_DB_PASSWORD = (Get-Content $credentials | Where-Object { $_ -like 'password=*' }).Substring(9)
    & java -jar $jar
    exit $LASTEXITCODE
}
