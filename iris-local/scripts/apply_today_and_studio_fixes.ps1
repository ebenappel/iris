$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $HOME 'Downloads\iris')

function Norm([string]$s) { return ($s -replace "`r`n", "`n") }

function Replace-Once([string]$text, [string]$old, [string]$new, [string]$label) {
    $old = Norm $old
    $new = Norm $new
    $i = $text.IndexOf($old, [StringComparison]::Ordinal)
    if ($i -lt 0) { throw "Expected text not found: $label" }
    if ($text.IndexOf($old, $i + 1, [StringComparison]::Ordinal) -ge 0) { throw "Expected text found more than once: $label" }
    return $text.Substring(0, $i) + $new + $text.Substring($i + $old.Length)
}

function Replace-Range([string]$text, [string]$start, [string]$end, [string]$new, [string]$label) {
    $start = Norm $start
    $end = Norm $end
    $new = Norm $new
    $i = $text.IndexOf($start, [StringComparison]::Ordinal)
    if ($i -lt 0) { throw "Start not found: $label" }
    if ($text.IndexOf($start, $i + 1, [StringComparison]::Ordinal) -ge 0) { throw "Start found more than once: $label" }
    $j = $text.IndexOf($end, $i, [StringComparison]::Ordinal)
    if ($j -lt 0) { throw "End not found: $label" }
    return $text.Substring(0, $i) + $new + $text.Substring($j + $end.Length)
}

function Read-Source([string]$path) {
    $raw = [IO.File]::ReadAllText($path)
    return @{ Crlf = $raw.Contains("`r`n"); Text = ($raw -replace "`r`n", "`n") }
}

function Write-Source([string]$path, $src, [string]$text) {
    if ($src.Crlf) { $text = $text -replace "`n", "`r`n" }
    [IO.File]::WriteAllText($path, $text, (New-Object System.Text.UTF8Encoding($false)))
}

$branch = 'feat/today-studio-fixes'
git fetch origin
git checkout $branch
git pull origin $branch

$ui = Join-Path (Get-Location) 'iris-local\app\src\main\java\au\iris\local\ui'
$companionDir = Join-Path (Get-Location) 'iris-local\app\src\main\java\au\iris\local\companion'
$todayPath = Join-Path $ui 'TodayHomeSheet.kt'
$studioPath = Join-Path $ui 'ThemeStudioSheet.kt'
$toolbarPath = Join-Path $ui 'ChatToolbar.kt'
$rendererPath = Join-Path $companionDir 'IrisCompanionRenderer.kt'

$today = Read-Source $todayPath
$studio = Read-Source $studioPath
$toolbar = Read-Source $toolbarPath
$renderer = Read-Source $rendererPath
$a = $today.Text
$b = $studio.Text
$c = $toolbar.Text
$d = $renderer.Text

# 1. Today: status chips wrap instead of splitting
$a = Replace-Once $a @'
import androidx.compose.foundation.layout.PaddingValues
'@ @'
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
'@ 'today imports'

$a = Replace-Once $a @'
@Composable
fun TodayHomeView(
'@ @'
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayHomeView(
'@ 'today opt-in'

$a = Replace-Once $a @'
            // Compact status row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
'@ @'
            // Compact status row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
'@ 'today status row'

# 2. Themes window: Gentle label and Use/Lock buttons
$b = Replace-Once $b @'
import androidx.compose.foundation.layout.Column
'@ @'
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
'@ 'studio imports'

$b = Replace-Once $b @'
@Composable
fun ThemeStudioDialog(
'@ @'
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioDialog(
'@ 'studio opt-in'

$levelOld = 'onClick = { onSetAnimationLevel(level) },'
$levelCount = ([regex]::Matches($b, [regex]::Escape($levelOld))).Count
if ($levelCount -ne 2) { throw "Expected 2 animation level buttons, found $levelCount" }
$levelNew = "onClick = { onSetAnimationLevel(level) },`n                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),"
$b = $b.Replace($levelOld, $levelNew)

$b = Replace-Once $b @'
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!pack.installed) {
'@ @'
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (!pack.installed) {
'@ 'studio pack buttons'

# 3. Companion card: full-width title and full-width buttons
$d = Replace-Once $d @'
                OutlinedButton(
                    onClick = onOpenThemeStudio,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text("Themes", maxLines = 1)
                }
'@ '' 'companion header button'

$d = Replace-Range $d @'
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleSilenceCompanion,
'@ @'
                Text("Change character", maxLines = 1)
            }
'@ @'
            OutlinedButton(
                onClick = onToggleSilenceCompanion,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text(if (companionSilenced) "Unsilence Companion" else "Silence Companion", maxLines = 1)
            }
            OutlinedButton(
                onClick = onHideCompanion,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Hide Companion", maxLines = 1)
            }
            OutlinedButton(
                onClick = { showAvatarPicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Change character", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenThemeStudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Open Themes", maxLines = 1)
            }
'@ 'companion buttons'

# 4. Talk toolbar: solid I'm not okay button
$c = Replace-Once $c 'import androidx.compose.material3.FilledTonalButton' 'import androidx.compose.material3.Button' 'toolbar import'
$c = Replace-Once $c @'
        FilledTonalButton(
            onClick = onNotOkay,
'@ @'
        Button(
            onClick = onNotOkay,
'@ 'toolbar button'

# All edits succeeded: write the files
Write-Source $todayPath $today $a
Write-Source $studioPath $studio $b
Write-Source $toolbarPath $toolbar $c
Write-Source $rendererPath $renderer $d

git diff --stat

$self = $PSCommandPath
Remove-Item -LiteralPath $self -Force
git add iris-local/app/src/main/java/au/iris/local/ui/TodayHomeSheet.kt iris-local/app/src/main/java/au/iris/local/ui/ThemeStudioSheet.kt iris-local/app/src/main/java/au/iris/local/ui/ChatToolbar.kt iris-local/app/src/main/java/au/iris/local/companion/IrisCompanionRenderer.kt
git add -A -- iris-local/scripts/apply_today_and_studio_fixes.ps1
git commit -m "Fix Today chips, Themes window buttons and companion card layout; solid I'm not okay button"
git push origin $branch
Write-Host 'Done. Tell Perplexity: pushed.'
