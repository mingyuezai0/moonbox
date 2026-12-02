# Publish local HEAD tree to GitHub via REST (git smart-HTTP blocked here).
# ASCII only.
$ErrorActionPreference = "Stop"
$git = "D:\git\Git\cmd\git.exe"
$gh = "C:\Program Files\GitHub CLI\gh.exe"
$repo = "mingyuezai0/moonbox"
$localBase = "b19ab69"                                  # local commit equal in content to remote main
$remoteCommit = "a9cdd671364e0787cf5b4b6e91edb55c7b32d2af"  # server-side commit (remote main)
$msg = "v0.2.6: staged attachments, tavern PNG triple fallback, reply-once per message, moment image viewer, info dots, drawer stays open, alias, detailed clock"

function GhJson([string[]]$a) {
    $out = & $gh @a
    $text = ($out | Out-String).Trim()
    if ([string]::IsNullOrWhiteSpace($text)) { throw "empty gh response for: $($a -join ' ')" }
    return $text | ConvertFrom-Json
}

Set-Location -LiteralPath "D:\deepseek project\Q-Like\Moonbox"
$files = & $git diff --name-only "$localBase..HEAD"
Write-Output "changed files: $($files.Count)"

$treeSha = (GhJson @('api', "repos/$repo/git/commits/$remoteCommit")).tree.sha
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
    [void]$entries.Add(@{ path = $f; mode = "100644"; type = "blob"; sha = $blob.sha })
}
Write-Output "blobs: $($entries.Count)"

$treeBody = @{ base_tree = $treeSha; tree = $entries } | ConvertTo-Json -Depth 6 -Compress
$tt = Join-Path $env:TEMP "mb_tree.json"
[IO.File]::WriteAllText($tt, $treeBody)
$newTree = (GhJson @('api', "repos/$repo/git/trees", '--method', 'POST', '--input', $tt)).sha

$commitBody = @{ message = $msg; tree = $newTree; parents = @($remoteCommit) } | ConvertTo-Json -Depth 4 -Compress
$cb = Join-Path $env:TEMP "mb_commit.json"
[IO.File]::WriteAllText($cb, $commitBody)
$newCommit = (GhJson @('api', "repos/$repo/git/commits", '--method', 'POST', '--input', $cb)).sha
Write-Output "new commit: $newCommit"

$refBody = @{ sha = $newCommit; force = $false } | ConvertTo-Json -Compress
$rb = Join-Path $env:TEMP "mb_ref.json"
[IO.File]::WriteAllText($rb, $refBody)
& $gh api "repos/$repo/git/refs/heads/main" --method PATCH --input $rb | Out-Null
Write-Output "remote main -> $newCommit"
