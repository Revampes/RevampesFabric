# For every @Inject/@ModifyArg/... handler in the mod's mixins, compare the
# handler's parameter list (minus the trailing CallbackInfo/Returnable) with the
# target method descriptors in the 26.3 jar, and report descriptor mismatches.
param(
    [string]$MixinsDir = 'src\main\java\xyz\revampes\Revamp\mixin',
    [string]$JarGlob = '.gradle\loom-cache\minecraftMaven\net\minecraft\minecraft-merged-*\26.3\*.jar',
    [string]$Javap = 'C:\Program Files\Java\jdk-25\bin\javap.exe'
)

$jar = (Get-ChildItem $JarGlob | Select-Object -First 1).FullName
$index = Get-Content 'mc263-index.txt'

function Resolve-TargetClass([string]$simpleName, [string]$fileText) {
    $imp = [regex]::Matches($fileText, "import\s+([A-Za-z0-9_.]+\.$([regex]::Escape($simpleName)))\s*;")
    if ($imp.Count -gt 0) { return $imp[0].Groups[1].Value }
    $hits = @($index | Where-Object { $_ -match "/$([regex]::Escape($simpleName))\.class$" })
    if ($hits.Count -eq 0) { return $null }
    if ($hits.Count -gt 1) {
        $pref = @($hits | Where-Object { $_ -match '^(net/minecraft/(client|world|server)|com/mojang/)' })
        if ($pref.Count -gt 0) { $hits = $pref }
    }
    return ($hits[0] -replace '\.class$','') -replace '/','.'
}

# javap prints parameters using short names; normalise to a comparable simple form
function Split-Params([string]$s) {
    $s = $s.Trim()
    if (-not $s) { return @() }
    $angle = 0; $paren = 0; $cur = ''; $out = @()
    foreach ($ch in $s.ToCharArray()) {
        if ($ch -eq '<') { $angle++ }
        elseif ($ch -eq '>') { $angle-- }
        elseif ($ch -eq '(') { $paren++ }
        elseif ($ch -eq ')') { $paren-- }
        if ($ch -eq ',' -and $angle -eq 0 -and $paren -eq 0) { $out += $cur.Trim(); $cur = '' }
        else { $cur += $ch }
    }
    if ($cur.Trim()) { $out += $cur.Trim() }
    return $out
}

$problems = @()

Get-ChildItem -Recurse -File -Filter '*.java' $MixinsDir | ForEach-Object {
    $file = $_
    $text = Get-Content $file.FullName -Raw
    $m = [regex]::Match($text, '@Mixin\(\s*([A-Za-z0-9_.]+)\.class')
    if (-not $m.Success) { return }
    $simple = $m.Groups[1].Value.Split('.')[-1]
    $target = Resolve-TargetClass $simple $text
    if (-not $target) { return }

    $methods = & $Javap -p -classpath $jar $target 2>$null

    # map handler name -> parameter simple types
    $handlers = @{}
    foreach ($hm in [regex]::Matches($text, '(?:private|public|protected)\s+static\s+(?:void|boolean|[\w.<>?, ]+)\s+(\w+)\s*\(([^)]*)\)')) {
        $handlers[$hm.Groups[1].Value] = (Split-Params $hm.Groups[2].Value)
    }
    foreach ($hm in [regex]::Matches($text, '(?:private|public|protected)\s+(?:void|boolean|[\w.<>?, ]+)\s+(\w+)\s*\(([^)]*)\)')) {
        $handlers[$hm.Groups[1].Value] = (Split-Params $hm.Groups[2].Value)
    }

    foreach ($mm in [regex]::Matches($text, 'method\s*=\s*"([^"]+)"[\s\S]{0,600}?(?:private|public|protected)\s+(?:static\s+)?(?:void|boolean|[\w.<>?, ]+)\s+(\w+)\s*\(')) {
        $want = $mm.Groups[1].Value
        $handler = $mm.Groups[2].Value
        if ($want -match '\(' -or $want -eq '<init>' -or $want -eq '<clinit>') { continue }

        $hp = $handlers[$handler]
        if (-not $hp) { continue }

        # drop trailing CallbackInfo / CallbackInfoReturnable (with optional generics)
        if ($hp.Count -gt 0 -and $hp[-1] -match '^CallbackInfo') { $hp = $hp[0..($hp.Count-2)] }
        # drop leading injected locals (@Local vars are not target params) - keep simple: ignore
        $hcount = if ($hp.Count -eq 1 -and $hp[0] -eq '') { 0 } else { $hp.Count }

        # strip @Local-leading handlers: Mixin allows handler params subset of target params
        # only for the tail CallbackInfo, so a *reduced* handler is fine; a *larger* one is not.
        $candidates = @($methods | Where-Object { $_ -match "\s$([regex]::Escape($want))\(" })
        if ($candidates.Count -eq 0) { $problems += "NOTFOUND  $($file.Name): $want"; continue }

        # handler may omit params (with explicit @At targets) but never exceed the target's.
        # A handler whose only body param is CallbackInfo/Operation is always fine.
        $virtual = @($hp | Where-Object { $_ -notmatch '^(CallbackInfo|Operation|Args$)' })
        $probe = $hp
        if ($hp.Count -eq 1 -and $hp[0] -match '^(Args|Operation<)') { $probe = @('Args-or-Operation') }
        elseif ($hp.Count -eq 0) { $probe = @() }

        $targetCounts = @()
        $match = $false
        foreach ($c in $candidates) {
            $pm = [regex]::Match($c, "$([regex]::Escape($want))\((.*)\)")
            if (-not $pm.Success) { continue }
            $tp = Split-Params $pm.Groups[1].Value
            $targetCounts += $tp.Count
            if ($probe.Count -le $tp.Count) {
                # when the handler mirrors the signature it must match exactly;
                # otherwise Mixin tolerates omission only when @At is not pointing at an arg
                if ($probe.Count -eq 0 -or $probe.Count -eq $tp.Count -or $probe[0] -match 'Args-or-Operation') {
                    $match = $true; break
                }
            }
        }
        if (-not $match -and $probe.Count -eq 0) { $match = $true }

        if (-not $match) {
            $problems += "MISMATCH  $($file.Name): handler $handler has $hcount [$($hp -join ' | ')] but $target#$want takes $($targetCounts -join '/'):"
            $candidates | ForEach-Object { $problems += "            $_" }
        }
    }
}

if ($problems.Count -eq 0) { Write-Host "All mixin handler descriptors match." }
else { $problems | ForEach-Object { Write-Host $_ } }
