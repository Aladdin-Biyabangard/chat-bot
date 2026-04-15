#.\bp.ps1 -Tag <tag>.
param(
    [Parameter(Mandatory = $true)]
    [string]$Tag,

    [Parameter(Mandatory = $false)]
    [string]$PropertiesFile = "gradle.properties"
)

$ErrorActionPreference = "Stop"

$projectScript = Join-Path $PSScriptRoot "ingressai-bp.ps1"

if (!(Test-Path $projectScript)) {
    throw "Project build/push script not found: $projectScript"
}

& $projectScript -Tag $Tag -PropertiesFile $PropertiesFile -UseProjectCommand
