$ErrorActionPreference = 'Stop'
$app = (Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.exe' | Where-Object { $_.BaseName -in @('WattleWrite','Iris','CineVault','FileWorks') } | Select-Object -First 1)
if (!$app) { throw 'Please extract the full application folder first.' }
$dest = Join-Path ([Environment]::GetFolderPath('DesktopDirectory')) ($app.BaseName + ' (portable).lnk')
if (Test-Path -LiteralPath $dest) { throw 'A portable shortcut already exists. Move it first to avoid overwriting it.' }
$shell = New-Object -ComObject WScript.Shell
$link = $shell.CreateShortcut($dest)
$link.TargetPath = $app.FullName
$link.WorkingDirectory = $PSScriptRoot
$link.IconLocation = $app.FullName + ',0'
$link.Save()
