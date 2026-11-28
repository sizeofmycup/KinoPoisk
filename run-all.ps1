$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$java = "C:\Program Files\Java\jdk-24\bin\java.exe"
$logs = Join-Path $root "logs"
New-Item -ItemType Directory -Force -Path $logs | Out-Null

# --- CHECK JARS ---
function Check-JarsExist() {
    $modules = @(
        "discovery-server\discovery-server-1.0.0.jar",
        "config-server\config-server-1.0.0.jar",
        "user-service\user-service-1.0.0.jar",
        "catalog-service\catalog-service-1.0.0.jar",
        "library-service\library-service-1.0.0.jar",
        "review-service\review-service-1.0.0.jar",
        "api-gateway\api-gateway-1.0.0.jar",
        "frontend\frontend-1.0.0.jar"
    )
    foreach ($m in $modules) {
        $path = Join-Path $root "$m"
        if (-not (Test-Path $path)) {
            return $false
        }
    }
    return $true
}

# --- BUILD PROJECT ---
function Build-Project() {
    Write-Host "`n=== BUILDING PROJECT (this may take a few minutes) ===" -ForegroundColor Cyan
    
    $mvnw = Join-Path $root "mvnw.cmd"
    if (Test-Path $mvnw) {
        & $mvnw clean package -DskipTests
    } else {
        $mvn = Get-Command mvn -ErrorAction SilentlyContinue
        if ($mvn) {
            & mvn clean package -DskipTests
        } else {
            Write-Host "`n[ERROR] mvnw.cmd and mvn not found." -ForegroundColor Red
            Write-Host "Please build the project manually in IntelliJ IDEA (Maven -> clean -> package)." -ForegroundColor Yellow
            exit 1
        }
    }
    
    if ($LASTEXITCODE -ne 0) {
        Write-Host "`n[ERROR] Build failed! Check console output." -ForegroundColor Red
        exit 1
    }
    Write-Host "`n=== BUILD SUCCESSFUL ===" -ForegroundColor Green
}

# --- MENU ---
Write-Host "Select launch mode:" -ForegroundColor Yellow
Write-Host "1 - Rebuild project and run (if you changed code)"
Write-Host "2 - Just run (fast, skip build)"
$choice = Read-Host "Enter 1 or 2"

if ($choice -eq "1") {
    Build-Project
} elseif ($choice -eq "2") {
    if (-not (Check-JarsExist)) {
        Write-Host "`n[WARNING] Some .jar files are missing. Starting build automatically..." -ForegroundColor Yellow
        Build-Project
    } else {
        Write-Host "`nAll .jar files found. Starting services..." -ForegroundColor Green
    }
} else {
    Write-Host "Invalid choice. Exiting." -ForegroundColor Red
    exit 1
}

# --- RUN SERVICES ---
function Start-Service-Jar([string]$module, [string]$jar) {
    $out = Join-Path $logs "$module.out.log"
    $err = Join-Path $logs "$module.err.log"
    Start-Process -FilePath $java -ArgumentList "-jar", (Join-Path $root "$module\target\$jar") `
        -RedirectStandardOutput $out -RedirectStandardError $err -WindowStyle Hidden
    Write-Host "  -> $module started (log: logs\$module.out.log)"
}

function Wait-Health([string]$name, [string]$url, [int]$timeoutSec) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $r = Invoke-RestMethod -Uri $url -TimeoutSec 3
            if ($r.status -eq "UP") {
                Write-Host "  [OK] $name is up ($url)"
                return $true
            }
        } catch { }
        Start-Sleep -Seconds 3
    }
    Write-Host "  [!]  $name did not respond within $timeoutSec sec ($url)" -ForegroundColor Red
    return $false
}

Write-Host "`n1/5 Discovery Server / Eureka (8761)"
Start-Service-Jar "discovery-server" "discovery-server-1.0.0.jar"
Wait-Health "discovery-server" "http://localhost:8761/actuator/health" 90

Write-Host "`n2/5 Config Server (8888)"
Start-Service-Jar "config-server" "config-server-1.0.0.jar"
Wait-Health "config-server" "http://localhost:8888/actuator/health" 90

Write-Host "`n3/5 Business services (8082-8085)"
Start-Service-Jar "user-service" "user-service-1.0.0.jar"
Start-Service-Jar "catalog-service" "catalog-service-1.0.0.jar"
Start-Service-Jar "library-service" "library-service-1.0.0.jar"
Start-Service-Jar "review-service" "review-service-1.0.0.jar"
Wait-Health "user-service" "http://localhost:8082/actuator/health" 120
Wait-Health "catalog-service" "http://localhost:8083/actuator/health" 120
Wait-Health "library-service" "http://localhost:8084/actuator/health" 120
Wait-Health "review-service" "http://localhost:8085/actuator/health" 120

Write-Host "`n4/5 API Gateway (8081)"
Start-Service-Jar "api-gateway" "api-gateway-1.0.0.jar"
Wait-Health "api-gateway" "http://localhost:8081/actuator/health" 90

Write-Host "`n5/5 Frontend (8080)"
Start-Service-Jar "frontend" "frontend-1.0.0.jar"
Wait-Health "frontend" "http://localhost:8080/actuator/health" 90

Write-Host "`nDone. Open the web UI: http://localhost:8080" -ForegroundColor Cyan