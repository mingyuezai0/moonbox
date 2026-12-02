# One-shot: publish local HEAD tree to GitHub via REST (git smart-HTTP blocked).
# ASCII only.
$ErrorActionPreference = "Stop"
$git = "D:\git\Git\cmd\git.exe"
$gh = "C:\Program Files\GitHub CLI\gh.exe"
$repo = "mingyuezai0/moonbox"
$base = "ad3975f43bbdc04af309f214556f9dc1cc11b539"   # remote main (v0.2.4)
$msg = "v0.2.5 fixes: tavern PNG iTXt/zTXt + base64 padding, auto-back after deleting a character"

function GhJson([string[]]$a) {
    $out = & $gh @a
    $text = ($out | Out-String).Trim()
    if ([string]::IsNullOrWhiteSpace($text)) { throw "empty gh response for: $($a -join ' ')" }
    return $text | ConvertFrom-Json
}

Set-Location -LiteralPath "D:\deepseek project\Q-Like\Moonbox"
$files = & $git diff --name-only "$base..HEAD"
Write-Output "changed files: $($files.Count)"

$treeSha = (GhJson @('api', "repos/$repo/git/commits/$base")).tree.sha
Write-Output "base tree: $treeSha"

$entries = New-Object System.Collections.ArrayList
$i = 0
foreach ($f in $files) {
    $full = Join-Path (Get-Location) $f
    if (-not (Test-Path -LiteralPath $full)) { continue }
    $i++
    $b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($full))
    $body = @{ content = $b64; encoding = "base64" } | ConvertTo-Json -Compress
    $tmp = Join-Path $env:TEMP ("mb_blob_$i.json")
    [IO.File]::WriteAllText($tmp, $body)
    $blob = GhJson @('api', "repos/$repo/git/blobs", '--method', 'POST', '--input', $tmp)
    if ([string]::IsNullOrWhiteSpace($blob.sha)) { throw "blob failed: $f" }
    [void]$entries.Add(@{ path = $f; mode = "100644"; type = "blob"; sha = $blob.sha })
}
Write-Output "blobs uploaded: $($entries.Count)"

$treeBody = @{ base_tree = $treeSha; tree = $entries } | ConvertTo-Json -Depth 6 -Compress
$tt = Join-Path $env:TEMP "mb_tree.json"
[IO.File]::WriteAllText($tt, $treeBody)
$newTree = (GhJson @('api', "repos/$repo/git/trees", '--method', 'POST', '--input', $tt)).sha
Write-Output "new tree: $newTree"

$commitBody = @{ message = $msg; tree = $newTree; parents = @($base) } | ConvertTo-Json -Depth 4 -Compress
$cb = Join-Path $env:TEMP "mb_commit.json"
[IO.File]::WriteAllText($cb, $commitBody)
$newCommit = (GhJson @('api', "repos/$repo/git/commits", '--method', 'POST', '--input', $cb)).sha
Write-Output "new commit: $newCommit"

$refBody = @{ sha = $newCommit; force = $true } | ConvertTo-Json -Compress
$rb = Join-Path $env:TEMP "mb_ref.json"
[IO.File]::WriteAllText($rb, $refBody)
& $gh api "repos/$repo/git/refs/heads/main" --method PATCH --input $rb | Out-Null
Write-Output "remote main -> $newCommit"
