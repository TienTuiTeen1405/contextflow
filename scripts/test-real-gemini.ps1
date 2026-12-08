param(
    [string]$TextModel = "",
    [string]$EmbeddingModel = "",
    [switch]$UseExistingDbKeys,
    [switch]$Docker,
    [switch]$SkipSmokeTest,
    [switch]$KeepSmokeProject,
    [switch]$KeepServicesRunning
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$DemoUserId = "d0000000-0000-4000-8000-000000000001"

function Read-DotEnvFile([string]$Path) {
    if (-not (Test-Path $Path)) {
        throw "Missing env file: $Path. Run 'npm run setup:local' first."
    }
    $map = @{}
    foreach ($line in Get-Content $Path) {
        $trimmed = $line.Trim()
        if ($trimmed -eq "" -or $trimmed.StartsWith("#")) { continue }
        $idx = $trimmed.IndexOf("=")
        if ($idx -gt 0) {
            $k = $trimmed.Substring(0, $idx).Trim()
            $v = $trimmed.Substring($idx + 1).Trim()
            $map[$k] = $v
        }
    }
    return $map
}

function Read-SecretPlaintext([string]$PromptText) {
    $sec = Read-Host -Prompt $PromptText -AsSecureString
    $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try {
        return [System.Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    } finally {
        if ($bstr -ne [IntPtr]::Zero) {
            [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
        }
    }
}

function Read-TierChoice([string]$PromptText, [string]$DefaultTier) {
    $raw = Read-Host "$PromptText (FREE/PAID, Enter = $DefaultTier)"
    if ([string]::IsNullOrWhiteSpace($raw)) { return $DefaultTier }
    $upper = $raw.Trim().ToUpperInvariant()
    if ($upper -notin @("FREE", "PAID", "UNKNOWN")) {
        throw "Invalid tier '$raw'. Allowed: FREE, PAID, UNKNOWN."
    }
    return $upper
}

function Invoke-ApiJson([string]$Method, [string]$Url, $Body = $null, [hashtable]$Headers = @{}) {
    $params = @{
        Method      = $Method
        Uri         = $Url
        Headers     = $Headers
        ContentType = "application/json; charset=utf-8"
    }
    if ($null -ne $Body) {
        $params["Body"] = ($Body | ConvertTo-Json -Depth 10 -Compress)
    }
    return Invoke-RestMethod @params
}

function Wait-ForJobStatus([string]$Url, [string[]]$TerminalStatuses, [int]$TimeoutSeconds = 90) {
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        $res = Invoke-ApiJson -Method "GET" -Url $Url
        if ($TerminalStatuses -contains $res.status) {
            return $res
        }
        if ($res.status -eq "FAILED" -or $res.status -eq "CANCELLED") {
            throw "Async job at $Url ended with status=$($res.status) error=$($res.errorCode)"
        }
        Start-Sleep -Milliseconds 750
    }
    throw "Timed out waiting for $Url (expected one of: $($TerminalStatuses -join ', '))"
}

$coreEnv = Read-DotEnvFile (Join-Path $RepoRoot "core-backend\.env")
$infraEnv = Read-DotEnvFile (Join-Path $RepoRoot "infra\.env")
$corePort = if ($Docker) { "8080" } elseif ($coreEnv["CF_CORE_PORT"]) { $coreEnv["CF_CORE_PORT"] } else { "18080" }
$coreBase = "http://127.0.0.1:$corePort"
$aiPort = "18000"
$aiBase = "http://127.0.0.1:$aiPort"

Write-Host "=== ContextFlow Real Gemini Key Seeder & Live Smoke ===" -ForegroundColor Cyan
Write-Host "Keys are read with masking and never echoed or written to disk."

$platformKey = ""
$userKey = ""
$aiProc = $null
$coreProc = $null
$projectId = $null
$projectName = "RealGeminiSmoke-" + (Get-Date -Format "yyyyMMdd-HHmmss")

try {
    if (-not $UseExistingDbKeys) {
        $platformKey = (Read-SecretPlaintext "1) Enter PLATFORM Gemini API Key (used for condense/chapters/embeddings)").Trim()
        if ([string]::IsNullOrWhiteSpace($platformKey)) {
            throw "Platform API Key is required."
        }
        $platformTier = Read-TierChoice "   Platform Key Tier" "FREE"

        $userKeyInput = (Read-SecretPlaintext "2) Enter USER BYOK Gemini API Key (Enter = reuse Platform key)").Trim()
        if ([string]::IsNullOrWhiteSpace($userKeyInput)) {
            $userKey = $platformKey
            $userTier = $platformTier
            Write-Host "   -> Reusing Platform key for Demo User ($userTier)."
        } else {
            $userKey = $userKeyInput
            $userTier = Read-TierChoice "   User BYOK Key Tier" "FREE"
        }

        if ([string]::IsNullOrWhiteSpace($TextModel)) {
            $tmInput = Read-Host "3) Optional INTERACTIONS model override (e.g. gemini-2.5-flash; Enter = keep DB default)"
            $TextModel = $tmInput.Trim()
        }
        if ([string]::IsNullOrWhiteSpace($EmbeddingModel)) {
            $emInput = Read-Host "4) Optional EMBEDDINGS model override (e.g. gemini-embedding-001; Enter = keep DB default)"
            $EmbeddingModel = $emInput.Trim()
        }
    } else {
        Write-Host "Using existing ACTIVE PLATFORM and USER credentials from PostgreSQL (-UseExistingDbKeys)."
    }

    if ($Docker) {
        Write-Host "`n[1-3/5] Building & starting full Docker stack (postgres + ai-service + core-backend + web)..." -ForegroundColor Yellow
        $env:CF_PROVIDER_MODE = "GEMINI_INTERACTIONS"
        $env:SPRING_PROFILES_ACTIVE = "local-demo"
        $env:CF_CREDENTIAL_KEK_V1 = $coreEnv["CF_CREDENTIAL_KEK_V1"]
        docker compose --env-file (Join-Path $RepoRoot "infra\.env") -f (Join-Path $RepoRoot "infra\compose.yaml") up --build -d --wait --wait-timeout 240
        if ($LASTEXITCODE -ne 0) { throw "Failed to start full Docker stack." }

        $aiMode = (docker exec contextflow-ai-service-1 python -c "import urllib.request, os, json; req = urllib.request.Request('http://127.0.0.1:8000/internal/v1/ai/status', headers={'Authorization': 'Bearer ' + os.environ['CF_INTERNAL_SERVICE_TOKEN']}); print(json.loads(urllib.request.urlopen(req, timeout=5).read())['mode'])").Trim()
        if ($aiMode -ne "GEMINI_INTERACTIONS") {
            throw "contextflow-ai-service-1 is running in '$aiMode' instead of GEMINI_INTERACTIONS."
        }
        $webHealth = Invoke-WebRequest -UseBasicParsing -Uri "http://127.0.0.1:3000/api/health" -TimeoutSec 5
        if ($webHealth.StatusCode -ne 200) {
            throw "contextflow-web-1 health check returned $($webHealth.StatusCode)."
        }
        Write-Host "   -> Docker stack healthy (ai-service=$aiMode, core-backend=$coreBase, web=http://127.0.0.1:3000)." -ForegroundColor Green
    } else {
        Write-Host "`n[1/5] Starting PostgreSQL (infra/compose.yaml)..." -ForegroundColor Yellow
        docker compose --env-file (Join-Path $RepoRoot "infra\.env") -f (Join-Path $RepoRoot "infra\compose.yaml") up -d --wait postgres
        if ($LASTEXITCODE -ne 0) { throw "Failed to start postgres container." }

        Write-Host "[2/5] Checking/Starting ai-service in GEMINI_INTERACTIONS mode..." -ForegroundColor Yellow
        $aiUp = $false
        $aiHeaders = @{ Authorization = "Bearer $($coreEnv['CF_INTERNAL_SERVICE_TOKEN'])" }
        try {
            $aiHealth = Invoke-RestMethod -Method GET -Uri "$aiBase/health" -TimeoutSec 2
            if ($aiHealth.status -eq "UP") {
                $aiStatus = Invoke-RestMethod -Method GET -Uri "$aiBase/internal/v1/ai/status" -Headers $aiHeaders -TimeoutSec 2
                if ($aiStatus.mode -ne "GEMINI_INTERACTIONS") {
                    throw "ai-service on $aiBase is already running in '$($aiStatus.mode)' mode. Stop it first and re-run."
                }
                $aiUp = $true
                Write-Host "   -> ai-service already running in GEMINI_INTERACTIONS mode."
            }
        } catch {
            if ($_.Exception.Message -like "*already running*") { throw }
        }
        if (-not $aiUp) {
            $aiOutLog = Join-Path $env:TEMP "cf-real-ai-service.out.log"
            $aiErrLog = Join-Path $env:TEMP "cf-real-ai-service.err.log"
            $env:CF_PROVIDER_MODE = "GEMINI_INTERACTIONS"
            $env:CF_INTERNAL_SERVICE_TOKEN = $coreEnv["CF_INTERNAL_SERVICE_TOKEN"]
            $venvUvicorn = Join-Path $RepoRoot "ai-service\.venv\Scripts\uvicorn.exe"
            if (Test-Path $venvUvicorn) {
                $aiProc = Start-Process -FilePath $venvUvicorn `
                    -ArgumentList "app.main:app", "--host", "127.0.0.1", "--port", $aiPort `
                    -WorkingDirectory (Join-Path $RepoRoot "ai-service") `
                    -RedirectStandardOutput $aiOutLog `
                    -RedirectStandardError $aiErrLog `
                    -PassThru
            } else {
                $aiProc = Start-Process -FilePath "uv" `
                    -ArgumentList "run", "uvicorn", "app.main:app", "--host", "127.0.0.1", "--port", $aiPort `
                    -WorkingDirectory (Join-Path $RepoRoot "ai-service") `
                    -RedirectStandardOutput $aiOutLog `
                    -RedirectStandardError $aiErrLog `
                    -PassThru
            }
            $deadline = (Get-Date).AddSeconds(45)
            while ((Get-Date) -lt $deadline) {
                Start-Sleep -Milliseconds 750
                try {
                    $h = Invoke-RestMethod -Method GET -Uri "$aiBase/health" -TimeoutSec 2
                    if ($h.status -eq "UP") {
                        $st = Invoke-RestMethod -Method GET -Uri "$aiBase/internal/v1/ai/status" -Headers $aiHeaders -TimeoutSec 2
                        if ($st.mode -eq "GEMINI_INTERACTIONS") { $aiUp = $true; break }
                    }
                } catch {}
            }
            if (-not $aiUp) { throw "ai-service failed to become healthy. Check $aiErrLog" }
            Write-Host "   -> ai-service started (PID=$($aiProc.Id), mode=GEMINI_INTERACTIONS)."
        }

        Write-Host "[3/5] Checking/Starting core-backend (local-demo + GEMINI_INTERACTIONS)..." -ForegroundColor Yellow
        $coreUp = $false
        try {
            $ch = Invoke-RestMethod -Method GET -Uri "$coreBase/actuator/health/readiness" -TimeoutSec 2
            if ($ch.status -eq "UP") { $coreUp = $true; Write-Host "   -> core-backend already running on $coreBase." }
        } catch {}
        if (-not $coreUp) {
            $coreOutLog = Join-Path $env:TEMP "cf-real-core-backend.out.log"
            $coreErrLog = Join-Path $env:TEMP "cf-real-core-backend.err.log"
            $env:SPRING_PROFILES_ACTIVE = "local-demo"
            $env:CF_PROVIDER_MODE = "GEMINI_INTERACTIONS"
            $jarPath = Join-Path $RepoRoot "core-backend\target\core-backend-0.1.0-SNAPSHOT.jar"
            if (Test-Path $jarPath) {
                $coreProc = Start-Process -FilePath "java" `
                    -ArgumentList "-jar", $jarPath `
                    -WorkingDirectory (Join-Path $RepoRoot "core-backend") `
                    -RedirectStandardOutput $coreOutLog `
                    -RedirectStandardError $coreErrLog `
                    -PassThru
            } else {
                $coreProc = Start-Process -FilePath (Join-Path $RepoRoot "core-backend\mvnw.cmd") `
                    -ArgumentList "spring-boot:run" `
                    -WorkingDirectory (Join-Path $RepoRoot "core-backend") `
                    -RedirectStandardOutput $coreOutLog `
                    -RedirectStandardError $coreErrLog `
                    -PassThru
            }
            $deadline = (Get-Date).AddSeconds(90)
            while ((Get-Date) -lt $deadline) {
                Start-Sleep -Milliseconds 1000
                try {
                    $ch = Invoke-RestMethod -Method GET -Uri "$coreBase/actuator/health/readiness" -TimeoutSec 2
                    if ($ch.status -eq "UP") { $coreUp = $true; break }
                } catch {}
            }
            if (-not $coreUp) { throw "core-backend failed readiness check. Check $coreErrLog" }
            Write-Host "   -> core-backend ready (PID=$($coreProc.Id))."
        }
    }

    $pgUser = $infraEnv["POSTGRES_USER"]
    $pgDb = $infraEnv["POSTGRES_DB"]

    if (-not $UseExistingDbKeys) {
        Write-Host "[4/5] Encrypting & seeding 2 keys into PostgreSQL (contextflow.ai_credentials)..." -ForegroundColor Yellow
        $payloadJson = @{
            kekBase64      = $coreEnv["CF_CREDENTIAL_KEK_V1"]
            userId         = $DemoUserId
            userKey        = $userKey
            userTier       = $userTier
            platformKey    = $platformKey
            platformTier   = $platformTier
            textModel      = $TextModel
            embeddingModel = $EmbeddingModel
        } | ConvertTo-Json -Compress

        $sql = $payloadJson | node (Join-Path $PSScriptRoot "real-gemini-crypto.mjs") --sql-from-stdin
        if ($LASTEXITCODE -ne 0) { throw "Failed to encrypt credentials in real-gemini-crypto.mjs." }
        $payloadJson = $null

        $sql | docker exec -i contextflow-postgres-1 psql -U $pgUser -d $pgDb -v ON_ERROR_STOP=1 | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "Failed to seed credentials into PostgreSQL." }
    } else {
        Write-Host "[4/5] Verifying existing ACTIVE credentials in PostgreSQL..." -ForegroundColor Yellow
        $activeCount = [int](docker exec contextflow-postgres-1 psql -U $pgUser -d $pgDb -t -A -c "SELECT COUNT(DISTINCT owner_scope) FROM contextflow.ai_credentials WHERE status = 'ACTIVE';")
        if ($activeCount -lt 2) {
            throw "Expected both PLATFORM and USER ACTIVE credentials in DB, found $activeCount. Re-run without -UseExistingDbKeys."
        }
    }

    Write-Host "   -> Active credentials in DB:"
    docker exec contextflow-postgres-1 psql -U $pgUser -d $pgDb -c "SELECT owner_scope, status, masked_label, declared_tier, kek_version FROM contextflow.ai_credentials WHERE status = 'ACTIVE' ORDER BY owner_scope;"

    if ($SkipSmokeTest) {
        Write-Host "`nSeed completed (-SkipSmokeTest set)." -ForegroundColor Green
        return
    }

    Write-Host "[5/5] Running REAL Gemini E2E smoke tests..." -ForegroundColor Yellow

    if (-not $UseExistingDbKeys) {
        # 1. Verify User BYOK key against real Gemini API
        $verifyRes = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/me/credential/verify" -Body @{ apiKey = $userKey }
        if (-not $verifyRes.valid) {
            throw "User API Key verification failed against Gemini: $($verifyRes.errorCode)"
        }
        Write-Host "   [PASS] Credential verify (real Gemini models.list): valid=true" -ForegroundColor Green
    }

    $credStatus = Invoke-ApiJson -Method "GET" -Url "$coreBase/api/v1/me/credential"
    Write-Host "   [PASS] GET /api/v1/me/credential: status=$($credStatus.status) label=$($credStatus.maskedLabel)" -ForegroundColor Green

    # 2. Create temp project + conversation
    $proj = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/projects" -Body @{ name = $projectName }
    $projectId = $proj.id
    $conv = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/projects/$projectId/conversations" -Body @{ title = "Real Gemini Smoke" }
    $convId = $conv.id
    $stageId = $conv.mainStageId
    Write-Host "   [PASS] Created project=$projectId conv=$convId stage=$stageId" -ForegroundColor Green

    # 3. Main Chat with real Gemini Interactions + Auto-KB + Embedding outbox
    $chatAccepted = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/ai/chat-requests" `
        -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() } `
        -Body @{
            projectId         = $projectId
            conversationId    = $convId
            mainStageId       = $stageId
            userContentBlocks = @(@{ type = "TEXT"; text = "Reply in one short sentence confirming PostgreSQL 16 works." })
        }
    $chatDone = Wait-ForJobStatus -Url "$coreBase/api/v1/ai/requests/$($chatAccepted.requestId)" -TerminalStatuses @("COMPLETED") -TimeoutSeconds 90
    $mainTurnId = $chatDone.turnId
    Write-Host "   [PASS] Main Chat COMPLETED (turnId=$mainTurnId)" -ForegroundColor Green

    # Wait briefly for EmbeddingOutboxWorker to embed the Auto-KB item via real Gemini Embeddings
    Start-Sleep -Seconds 3
    $outboxRes = docker exec contextflow-postgres-1 psql -U $pgUser -d $pgDb -t -A -c "SELECT status FROM contextflow.embedding_outbox WHERE project_id = '$projectId' LIMIT 1;"
    Write-Host "   [INFO] Auto-KB embedding_outbox status: $outboxRes" -ForegroundColor Cyan

    # 4. Sub-Branch + Condense (Platform Key)
    $branch = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/projects/$projectId/conversations/$convId/stages/$stageId/sub-branches" `
        -Body @{ anchorTurnId = $mainTurnId; title = "Cache check" }
    $sbChat = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/ai/chat-requests" `
        -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() } `
        -Body @{
            projectId         = $projectId
            conversationId    = $convId
            mainStageId       = $stageId
            subBranchId       = $branch.id
            userContentBlocks = @(@{ type = "TEXT"; text = "One sentence: why use Redis for short TTL?" })
        }
    $null = Wait-ForJobStatus -Url "$coreBase/api/v1/ai/requests/$($sbChat.requestId)" -TerminalStatuses @("COMPLETED") -TimeoutSeconds 90
    $condenseAccepted = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/projects/$projectId/conversations/$convId/sub-branches/$($branch.id)/condense" `
        -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() } `
        -Body @{ mode = "ALL" }
    $condenseDone = Wait-ForJobStatus -Url "$coreBase/api/v1/projects/$projectId/conversations/$convId/sub-branches/$($branch.id)/condense/$($condenseAccepted.jobId)" `
        -TerminalStatuses @("REVIEW_REQUIRED", "COMPLETED") -TimeoutSeconds 90
    Write-Host "   [PASS] Sub-Branch Condense status=$($condenseDone.status)" -ForegroundColor Green

    # 5. Chapter Topic Detection (Platform Key)
    $topicsAccepted = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/projects/$projectId/conversations/$convId/stages/$stageId/chapters/detect-topics" `
        -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() }
    $topicsDone = Wait-ForJobStatus -Url "$coreBase/api/v1/projects/$projectId/conversations/$convId/jobs/$($topicsAccepted.jobId)" `
        -TerminalStatuses @("COMPLETED") -TimeoutSeconds 90
    Write-Host "   [PASS] Chapter Topic Detection suggestions=$($topicsDone.suggestions.Count)" -ForegroundColor Green

    # 6. Export Project Archive
    $exportAccepted = Invoke-ApiJson -Method "POST" -Url "$coreBase/api/v1/exports" `
        -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() } `
        -Body @{ exportScope = "PROJECT_ARCHIVE"; exportFormat = "MARKDOWN"; projectId = $projectId }
    $exportDone = Wait-ForJobStatus -Url "$coreBase/api/v1/exports/$($exportAccepted.id)" -TerminalStatuses @("COMPLETED") -TimeoutSeconds 60
    Write-Host "   [PASS] Export COMPLETED (exportId=$($exportDone.id), size=$($exportDone.fileSizeBytes) bytes)" -ForegroundColor Green

    Write-Host "`nALL REAL GEMINI E2E SMOKE CHECKS PASSED!" -ForegroundColor Green
} finally {
    $platformKey = $null
    $userKey = $null
    $userKeyInput = $null
    if ($projectId -and -not $KeepSmokeProject) {
        try {
            Invoke-ApiJson -Method "DELETE" -Url "$coreBase/api/v1/projects/$projectId" `
                -Headers @{ "Idempotency-Key" = [guid]::NewGuid().ToString() } `
                -Body @{ confirmProjectName = $projectName } | Out-Null
            Write-Host "Cleaned up smoke project $projectId."
        } catch {
            Write-Warning "Failed to clean up smoke project ${projectId}: $($_.Exception.Message)"
        }
    }
    Remove-Item Env:CF_CREDENTIAL_KEK_V1 -ErrorAction SilentlyContinue
    if (-not $KeepServicesRunning) {
        if ($Docker) {
            docker compose --env-file (Join-Path $RepoRoot "infra\.env") -f (Join-Path $RepoRoot "infra\compose.yaml") stop web core-backend ai-service | Out-Null
        }
        if ($coreProc -and -not $coreProc.HasExited) { & taskkill /PID $coreProc.Id /T /F 2>$null | Out-Null }
        if ($aiProc -and -not $aiProc.HasExited) { & taskkill /PID $aiProc.Id /T /F 2>$null | Out-Null }
    }
}
