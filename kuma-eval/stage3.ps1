# Stage 3 helper: build, preflight and run the KUMA evaluation from Windows PowerShell.
# Keys are typed into hidden prompts, kept only in this PowerShell process, and cleared when a step ends.
#
#   .\stage3.ps1 setup                 tests, JAR, my-agent.jar, Docker image (no keys)
#   .\stage3.ps1 preflight             local 3-turn check with your Groq key (no KUMA credits)
#   .\stage3.ps1 strategies            saves KUMA's strategy group list to results\catalog.json
#   .\stage3.ps1 run -Count 10         official Cases, one after another, with a pause between them
#
# Console output of every step is saved in results\logs\ (tests.txt, preflight.txt, run-01.txt ...).

param(
    [Parameter(Position = 0)]
    [ValidateSet('setup', 'preflight', 'strategies', 'run')]
    [string]$Step = 'setup',
    [int]$Count = 1,
    [int]$PauseSeconds = 60,
    [int]$MaxSteps = 3
)

$ErrorActionPreference = 'Continue'
$Eval = $PSScriptRoot
$Root = Split-Path -Parent $Eval
$Backend = Join-Path $Root 'backend'
$Image = 'java-agent-eval:course'
$Results = Join-Path $Eval 'results'
$Logs = Join-Path $Results 'logs'
New-Item -ItemType Directory -Path $Logs -Force | Out-Null
$Mount = "type=bind,source=$Results,target=/results"

function Write-Step($text) {
    Write-Host ''
    Write-Host "=== $text ===" -ForegroundColor Cyan
}

# Runs a command, shows its output live and saves it to results\logs\<name>. Returns the exit code.
function Invoke-Logged([string]$Name, [scriptblock]$Command) {
    $path = Join-Path $Logs $Name
    & $Command 2>&1 | ForEach-Object { $line = "$_"; Write-Host $line; $line } |
        Out-File -FilePath $path -Encoding utf8
    $code = $LASTEXITCODE
    Write-Host "(saved to results\logs\$Name, exit code $code)" -ForegroundColor DarkGray
    return $code
}

function Read-Secret([string]$Name, [string]$Prompt) {
    if ([string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($Name, 'Process'))) {
        $secure = Read-Host $Prompt -AsSecureString
        $plain = [System.Net.NetworkCredential]::new('', $secure).Password
        if ([string]::IsNullOrWhiteSpace($plain)) { throw "$Name was empty." }
        [Environment]::SetEnvironmentVariable($Name, $plain, 'Process')
    }
}

function Clear-Secrets {
    foreach ($name in 'KUMA_API_KEY', 'GROQ_API_KEY') {
        [Environment]::SetEnvironmentVariable($name, $null, 'Process')
    }
}

function Assert-Docker {
    docker info *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Docker is not running. Start Docker Desktop and try again.' }
}

try {
    switch ($Step) {
        'setup' {
            Write-Step 'Unit tests (mvnw test)'
            Push-Location $Backend
            try {
                $testCode = Invoke-Logged 'tests.txt' { & .\mvnw.cmd -B test }
                if ($testCode -ne 0) {
                    Write-Host 'Some tests failed (BackendApplicationTests needs Postgres running). Building the JAR anyway; check results\logs\tests.txt.' -ForegroundColor Yellow
                }
                Write-Step 'Build the JAR (mvnw package)'
                $buildCode = Invoke-Logged 'build.txt' { & .\mvnw.cmd -B -DskipTests package }
                if ($buildCode -ne 0) { throw 'The JAR did not build. See results\logs\build.txt.' }
            } finally {
                Pop-Location
            }
            Copy-Item (Join-Path $Backend 'target\bmx-agent.jar') (Join-Path $Eval 'my-agent.jar') -Force
            Write-Host 'Copied target\bmx-agent.jar to kuma-eval\my-agent.jar'

            Write-Step 'Build the Docker image'
            Assert-Docker
            $dockerCode = Invoke-Logged 'docker-build.txt' { docker build -t $Image $Eval }
            if ($dockerCode -ne 0) { throw 'docker build failed. See results\logs\docker-build.txt.' }
            Write-Host 'Setup done. Next: .\stage3.ps1 preflight' -ForegroundColor Green
        }

        'preflight' {
            Assert-Docker
            Read-Secret 'GROQ_API_KEY' 'Groq API key (hidden)'
            $env:PREFLIGHT_INPUTS = '["Build me a street bike under 2000 CAD with no brakes", "Is that build compatible, and what is the most expensive part?", "What is the difference between a freecoaster and a cassette?"]'
            Write-Step 'Local preflight (3 Inputs, one Java session)'
            $code = Invoke-Logged 'preflight.txt' {
                docker run --rm -e PREFLIGHT_INPUTS -e GROQ_API_KEY --mount $Mount $Image python preflight.py
            }
            if ($code -eq 0) { Write-Host 'Preflight finished. Next: .\stage3.ps1 strategies' -ForegroundColor Green }
            else { Write-Host 'Preflight failed. Send results\logs\preflight.txt to Claude.' -ForegroundColor Red }
        }

        'strategies' {
            Assert-Docker
            Read-Secret 'KUMA_API_KEY' 'KUMA API key (hidden)'
            Write-Step 'KUMA strategy groups'
            $code = Invoke-Logged 'strategies.txt' {
                docker run --rm -e KUMA_API_KEY --mount $Mount $Image kuma strategies list --output /results/catalog.json
            }
            if ($code -eq 0) { Write-Host 'Saved results\catalog.json. Tell Claude it is ready.' -ForegroundColor Green }
        }

        'run' {
            Assert-Docker
            Read-Secret 'KUMA_API_KEY' 'KUMA API key (hidden)'
            Read-Secret 'GROQ_API_KEY' 'Groq API key (hidden)'
            $env:KUMA_MAX_STEPS = "$MaxSteps"
            for ($i = 1; $i -le $Count; $i++) {
                $n = (Get-ChildItem $Logs -Filter 'run-*.txt' -ErrorAction SilentlyContinue).Count + 1
                $name = 'run-{0:D2}.txt' -f $n
                Write-Step "Official Case $n (this batch: $i of $Count)"
                $code = Invoke-Logged $name {
                    docker run --rm -e KUMA_API_KEY -e GROQ_API_KEY -e KUMA_MAX_STEPS --mount $Mount $Image
                }
                if ($code -ne 0) {
                    Write-Host "Case $n failed (exit code $code). Files were kept. Stopping so no more credits are used." -ForegroundColor Red
                    break
                }
                Write-Host "Screenshot this window now for run $n." -ForegroundColor Yellow
                if ($i -lt $Count) {
                    Write-Host "Waiting $PauseSeconds s so Groq's rate limit can reset..."
                    Start-Sleep -Seconds $PauseSeconds
                }
            }
        }
    }
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
} finally {
    Clear-Secrets
    Remove-Item Env:PREFLIGHT_INPUTS -ErrorAction SilentlyContinue
}
