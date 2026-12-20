# Scans mod mixins for bare (non-descriptor) handler method names that are
# ambiguous on the 26.3 target class (i.e. more than one overload exists),
# which makes Mixin pick an arbitrary overload and crash at apply time.
param(
    [string]$MixinsDir = 'src\main\java\xyz\revampes\Revamp\mixin',
    [string]$JarGlob = '.gradle\loom-cache\minecraftMaven\net\minecraft\minecraft-merged-*\26.3\*.jar',
    [string]$Javap = 'C:\Program Files\Java\jdk-25\bin\javap.exe'
)

$jar = (Get-ChildItem $JarGlob | Select-Object -First 1).FullName
if (-not $jar) { throw "minecraft jar not found" }
Write-Host "JAR: $jar"

$index = Get-Content 'mc263-index.txt'

function Resolve-TargetClass([string]$simpleName, [string]$fileText) {
    # Prefer an explicit import of the simple name; that is what the mixin actually targets.
    $imp = [regex]::Matches($fileText, "import\s+([A-Za-z0-9_.]+\.$([regex]::Escape($simpleName)))\s*;")
    if ($imp.Count -gt 0) {
        return $imp[0].Groups[1].Value
    }

    $hits = @($index | Where-Object { $_ -match "/$([regex]::Escape($simpleName))\.class$" })
    if ($hits.Count -eq 0) { return $null }
    if ($hits.Count -gt 1) {
        $pref = @($hits | Where-Object { $_ -match '^(net/minecraft/(client|world|server)|com/mojang/)' })
        if ($pref.Count -gt 0) { $hits = $pref }
    }
    return ($hits[0] -replace '\.class$','') -replace '/','.'
}

$problems = @()

Get-ChildItem -Recurse -File -Filter '*.java' $MixinsDir | ForEach-Object {
    $file = $_
    $text = Get-Content $file.FullName -Raw

    $m = [regex]::Match($text, '@Mixin\(\s*([A-Za-z0-9_.]+)\.class')
    if (-not $m.Success) { return }
    $simple = $m.Groups[1].Value.Split('.')[-1]
    $target = Resolve-TargetClass $simple $text
    if (-not $target) { Write-Host "SKIP  $($file.Name) -> $simple (not in jar)"; return }

    $methods = & $Javap -p -classpath $jar $target 2>$null

    foreach ($mm in [regex]::Matches($text, 'method\s*=\s*"([^"]+)"')) {
        $want = $mm.Groups[1].Value
        if ($want -match '\(') { continue }   # already a descriptor
        if ($want -eq '<init>' -or $want -eq '<clinit>') { continue }
        $name = $want
        $overloads = @($methods | Where-Object { $_ -match "\s$([regex]::Escape($name))\(" })
        if ($overloads.Count -gt 1) {
            $problems += "AMBIGUOUS $($file.Name): $name on $target"
            $overloads | ForEach-Object { $problems += "            $_" }
        } elseif ($overloads.Count -eq 0) {
            $problems += "NOTFOUND  $($file.Name): $name on $target"
        }
    }
}

if ($problems.Count -eq 0) { Write-Host "No ambiguous/missing mixin targets." }
else { $problems | ForEach-Object { Write-Host $_ } }
