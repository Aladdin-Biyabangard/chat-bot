param(
    [Parameter(Mandatory = $true)]
    [string]$Tag,

    [Parameter(Mandatory = $false)]
    [string]$PropertiesFile = "gradle.properties",

    [Parameter(Mandatory = $false)]
    [switch]$UseProjectCommand
)

$ErrorActionPreference = "Stop"

function Get-PropertyValue {
    param(
        [string]$Content,
        [string]$Key
    )

    $pattern = "(?m)^\s*$([regex]::Escape($Key))\s*=\s*(.+)\s*$"
    $match = [regex]::Match($Content, $pattern)
    if ($match.Success) {
        return $match.Groups[1].Value.Trim()
    }
    return $null
}

$scriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$requiredFiles = @("settings.gradle", "build.gradle", "Dockerfile")

foreach ($file in $requiredFiles) {
    if (!(Test-Path (Join-Path $scriptRoot $file))) {
        throw "This script is bound to ai-chat-bot project root and cannot run here."
    }
}

if (-not $UseProjectCommand) {
    throw "Direct run is blocked. Use the project command: .\bp.ps1 -Tag <tag>"
}

$resolvedPropertiesFile = Join-Path $scriptRoot $PropertiesFile

if (!(Test-Path $resolvedPropertiesFile)) {
    throw "Properties file not found: $PropertiesFile"
}

$propertiesContent = Get-Content $resolvedPropertiesFile -Raw
$dockerHubUsername = Get-PropertyValue -Content $propertiesContent -Key "dockerHubUsername"
$dockerHubPassword = Get-PropertyValue -Content $propertiesContent -Key "dockerHubPassword"
$dockerRepoUrl = Get-PropertyValue -Content $propertiesContent -Key "dockerRepoUrl"

if ([string]::IsNullOrWhiteSpace($dockerHubUsername)) {
    throw "dockerHubUsername not found in $resolvedPropertiesFile"
}
if ([string]::IsNullOrWhiteSpace($dockerHubPassword)) {
    throw "dockerHubPassword not found in $resolvedPropertiesFile"
}
if ([string]::IsNullOrWhiteSpace($dockerRepoUrl)) {
    $dockerRepoUrl = $dockerHubUsername
}

$backendImage = "$dockerRepoUrl/chat-bot:$Tag"

Write-Host "Docker login check..." -ForegroundColor Cyan
docker info | Out-Null

Write-Host "Docker Hub login..." -ForegroundColor Cyan
$dockerHubPassword | docker login --username $dockerHubUsername --password-stdin

Write-Host "Building backend image: $backendImage" -ForegroundColor Yellow
docker build `
  -t $backendImage `
  -f Dockerfile `
  .

Write-Host "Pushing backend image..." -ForegroundColor Green
docker push $backendImage

Write-Host ""
Write-Host "Done." -ForegroundColor Green
Write-Host "Backend : $backendImage"

