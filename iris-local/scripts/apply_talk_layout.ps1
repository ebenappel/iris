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

$branch = 'feat/talk-layout-skin'
git fetch origin
git checkout $branch
git pull origin $branch

$ui = Join-Path (Get-Location) 'iris-local\app\src\main\java\au\iris\local\ui'
$appPath = Join-Path $ui 'IrisLocalApp.kt'
$studioPath = Join-Path $ui 'ThemeStudioSheet.kt'
$app = Read-Source $appPath
$studio = Read-Source $studioPath
$t = $app.Text
$s = $studio.Text

# 1. Top bar and bottom bar regions
$a = $t.IndexOf('private fun IrisTopBar(', [StringComparison]::Ordinal)
$b = $t.IndexOf('private fun IrisBottomNav(', [StringComparison]::Ordinal)
$c = $t.IndexOf('private fun LowEnergyHomeView(', [StringComparison]::Ordinal)
if ($a -lt 0 -or $b -lt $a -or $c -lt $b) { throw 'Top bar or bottom bar not found' }
$head = $t.Substring(0, $a)
$top = $t.Substring($a, $b - $a)
$nav = $t.Substring($b, $c - $b)
$tail = $t.Substring($c)

$top = Replace-Once $top @'
                text = "Iris Local",
                style = MaterialTheme.typography.titleLarge,
'@ @'
                text = "Iris Local",
                style = MaterialTheme.typography.titleMedium,
'@ 'top bar title'

$padOld = 'contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),'
$padCount = ([regex]::Matches($top, [regex]::Escape($padOld))).Count
if ($padCount -ne 3) { throw "Expected 3 top bar paddings, found $padCount" }
$top = $top.Replace($padOld, 'contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),')

$top = Replace-Once $top 'horizontalArrangement = Arrangement.spacedBy(8.dp),' 'horizontalArrangement = Arrangement.spacedBy(6.dp),' 'top bar spacing'

$labelPattern = 'label = \{ Text\("(\w+)"\) \},'
$labelCount = ([regex]::Matches($nav, $labelPattern)).Count
if ($labelCount -ne 6) { throw "Expected 6 bottom bar labels, found $labelCount" }
$nav = [regex]::Replace($nav, $labelPattern, 'label = { Text("$1", maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall) },')

$t = $head + $top + $nav + $tail

# 2. Talk toolbar: replace the squashed row of buttons
$t = Replace-Range $t @'
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    IconButton(
                        onClick = { showSearchSheet = true },
'@ @'
                    TextButton(
                        onClick = onNewChat,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("New chat")
                    }
                }
'@ @'
                ChatToolbar(
                    onSearch = { showSearchSheet = true },
                    onNotes = { showNotesSheet = true },
                    onExportMarkdown = {
                        val (fileName, md) = onBuildActiveChatMarkdown()
                        markdownExportPayload = Triple("Export Chat (.md)", fileName, md)
                    },
                    onHistory = { showHistorySheet = true },
                    onNewChat = onNewChat,
                    onControls = onOpenCompanionControls,
                    onHub = onOpenWorkspaceHub,
                    onLife = onOpenLifeAndWebHub,
                    onBriefing = onOpenBriefingAndExtras,
                    onNotOkay = onOpenNotOkaySupport,
                )
'@ 'talk toolbar'

# 3. Input area: remove the in-row text box first, then add a full-width one above the buttons
$t = Replace-Range $t @'
            NativeSpellcheckEditText(
                value = inputText,
'@ @'
                    .weight(1f)
                    .defaultMinSize(minHeight = 56.dp),
            )
'@ @'
            Spacer(modifier = Modifier.weight(1f))
'@ 'in-row text box'

$t = Replace-Once $t @'
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = { showPhotoSourceSheet = true },
'@ @'
        NativeSpellcheckEditText(
            value = inputText,
            onValueChange = { inputText = it },
            hint = if (state.prefs.lowEnergyMode) {
                "A short note is plenty..."
            } else {
                "Write calmly here..."
            },
            textSizeSp = state.prefs.bodyFontSizeSp.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp)
                .defaultMinSize(minHeight = 56.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = { showPhotoSourceSheet = true },
'@ 'input row'

# 4. Theme Studio: Background detail slider
$s = Replace-Once $s @'
import au.iris.local.theme.ThemePackLabels
'@ @'
import au.iris.local.theme.ThemePackLabels
import au.iris.local.ui.theme.BackgroundDetailControl
'@ 'theme studio import'

$s = Replace-Once $s @'
                Slider(
                    value = settings.cartoonIntensity,
                    onValueChange = onSetCartoonIntensity,
                    valueRange = 0f..1f,
                )
'@ @'
                Slider(
                    value = settings.cartoonIntensity,
                    onValueChange = onSetCartoonIntensity,
                    valueRange = 0f..1f,
                )
                BackgroundDetailControl()
'@ 'theme studio slider'

# All edits succeeded: write the files
Write-Source $appPath $app $t
Write-Source $studioPath $studio $s

git diff --stat

$self = $PSCommandPath
Remove-Item -LiteralPath $self -Force
git add iris-local/app/src/main/java/au/iris/local/ui/IrisLocalApp.kt iris-local/app/src/main/java/au/iris/local/ui/ThemeStudioSheet.kt
git add -A -- iris-local/scripts/apply_talk_layout.ps1
git commit -m "Fix Talk layout, top and bottom bars; add Background detail slider to Theme Studio"
git push origin $branch
Write-Host 'Done. Tell Perplexity: pushed.'
