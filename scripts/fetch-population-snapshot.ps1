param(
    [string]$ApiUrl = "https://data.go.th/api/3/action/datastore_search?resource_id=731f29c0-be47-45b0-8a04-7629574c34ca&limit=20000"
)

$ErrorActionPreference = "Stop"
$repositoryRoot = Split-Path -Parent $PSScriptRoot
$snapshotDirectory = Join-Path $repositoryRoot "src\main\resources\data"
$snapshotPath = Join-Path $snapshotDirectory "population-snapshot.json"
$temporaryPath = Join-Path ([System.IO.Path]::GetTempPath()) ("population-snapshot-" + [guid]::NewGuid() + ".json")

try {
    Invoke-WebRequest -Uri $ApiUrl -OutFile $temporaryPath -TimeoutSec 90 -UseBasicParsing
    $payload = [System.IO.File]::ReadAllText($temporaryPath, [System.Text.Encoding]::UTF8) | ConvertFrom-Json
    $records = @($payload.result.records)

    if (-not $payload.success -or $records.Count -eq 0) {
        throw "The API response did not contain usable population records."
    }
    if ($payload.result.total -and $records.Count -lt [int]$payload.result.total) {
        throw "The API returned $($records.Count) of $($payload.result.total) records; snapshot was not updated."
    }

    New-Item -ItemType Directory -Path $snapshotDirectory -Force | Out-Null
    Move-Item -LiteralPath $temporaryPath -Destination $snapshotPath -Force
    Write-Output "Saved $($records.Count) records to $snapshotPath"
}
finally {
    if (Test-Path -LiteralPath $temporaryPath) {
        Remove-Item -LiteralPath $temporaryPath
    }
}
