# Runs MyDBoxClient with the values from .env loaded into this process only.
# Nothing is written anywhere, and only variable NAMES are printed, never values.
#
# Usage, from the repo root:
#   powershell -ExecutionPolicy Bypass -File rest\DropBox_MyDBoxClient\run-dropbox.ps1
# Then open http://localhost:8080/MyDBoxClient/   (stop with Ctrl+C)

param(
    [string]$EnvFile = (Join-Path $PSScriptRoot '.env')
)

if (-not (Test-Path $EnvFile)) {
    Write-Host "No .env found at $EnvFile. Copy .env.example to .env and fill it in."
    exit 1
}

$loaded = @()
foreach ($line in Get-Content $EnvFile) {
    $line = $line.Trim()
    if ($line -eq '' -or $line.StartsWith('#') -or -not $line.Contains('=')) { continue }
    $name, $value = $line.Split('=', 2)
    $name = $name.Trim()
    $value = $value.Trim().Trim('"')
    Set-Item -Path "Env:$name" -Value $value
    $loaded += $name
}
Write-Host ("Loaded from .env: " + ($loaded -join ', '))

foreach ($required in 'DROPBOX_APP_KEY', 'DROPBOX_APP_SECRET') {
    if (-not (Test-Path "Env:$required")) {
        Write-Host "Missing $required in .env (names must match .env.example)."
        exit 1
    }
}

$repoRoot = Resolve-Path (Join-Path $PSScriptRoot '..\..')
try {
    Push-Location $repoRoot
    & .\mvnw.cmd -f rest\DropBox_MyDBoxClient\pom.xml jetty:run
} finally {
    Pop-Location
    foreach ($name in $loaded) { Remove-Item -Path "Env:$name" -ErrorAction SilentlyContinue }
}
