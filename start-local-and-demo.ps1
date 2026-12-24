$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$jarPath = Join-Path $projectRoot 'target\taskmail-assist-0.0.1-SNAPSHOT.jar'
$javaPath = (Get-Command java -ErrorAction Stop).Source

function Test-LoginEndpoint([int]$Port) {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:$Port/login" -UseBasicParsing -TimeoutSec 2
        return $response.StatusCode -eq 200
    } catch {
        return $false
    }
}

function Start-App([string]$Profile, [int]$Port, [string]$LogName) {
    if (Test-LoginEndpoint $Port) {
        Write-Host "Port $Port is already serving the login page."
        return
    }

    $listeners = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    if ($listeners) {
        throw "Port $Port is occupied by another service. Close it before starting the $Profile app."
    }

    $outLog = Join-Path $projectRoot "data\$LogName-out.log"
    $errLog = Join-Path $projectRoot "data\$LogName-err.log"
    Start-Process -FilePath $javaPath `
        -ArgumentList @('-jar', ('"' + $jarPath + '"'), "--spring.profiles.active=$Profile", "--server.port=$Port") `
        -WorkingDirectory $projectRoot -WindowStyle Hidden `
        -RedirectStandardOutput $outLog -RedirectStandardError $errLog | Out-Null
}

New-Item -ItemType Directory -Path (Join-Path $projectRoot 'data') -Force | Out-Null
if (-not (Test-Path -LiteralPath $jarPath)) {
    & (Join-Path $projectRoot 'mvnw.cmd') -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Maven package failed; see the build output above.' }
}

Start-App 'local' 8080 'local-server'
Start-App 'demo' 8081 'demo-server'

$deadline = [DateTime]::UtcNow.AddSeconds(60)
do {
    $localReady = Test-LoginEndpoint 8080
    $demoReady = Test-LoginEndpoint 8081
    if ($localReady -and $demoReady) { break }
    Start-Sleep -Seconds 1
} while ([DateTime]::UtcNow -lt $deadline)

if (-not $localReady -or -not $demoReady) {
    throw "Startup timed out. Check data\local-server-err.log and data\demo-server-err.log."
}

Write-Host 'Regular login: http://localhost:8080/login'
Write-Host 'Demo login/start: http://localhost:8081/demo/start'
