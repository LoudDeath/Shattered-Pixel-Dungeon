param(
    [Parameter(Mandatory)][string]$AppId,
    [string]$Distribution = (Join-Path $PSScriptRoot 'distribution')
)
$ErrorActionPreference = 'Stop'
if ($AppId -notmatch '^(?:0\.)?([1-9][0-9]{0,7})$' -or [int]$Matches[1] -gt 16777215) {
    throw 'Expected a numeric App ID or GCID 0.APP_ID.'
}
$id = $Matches[1]
if (!(Test-Path -LiteralPath (Join-Path $Distribution 'Shattered Pixel Dungeon.exe'))) {
    throw 'VK Play client not found.'
}
$path = Join-Path $Distribution 'steam_appid.txt'
if ((Test-Path -LiteralPath $path) -and (Get-Content -Raw -LiteralPath $path).Trim() -ne $id) {
    throw 'Existing project ID differs. Check the target folder.'
}
Set-Content -LiteralPath $path -Value $id -Encoding ascii -NoNewline
Write-Output "Configured VK Play App ID $id"
