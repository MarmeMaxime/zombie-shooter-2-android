# Envoie une nouvelle version AUX JOUEURS :   powershell -ExecutionPolicy Bypass -File publier.ps1 1.2
# C'est la seule facon de le faire : committer et pousser ne change rien pour eux.
# Fabrique et signe le jeu ici, puis l'envoie a GitHub, qui le publie (quelques minutes, onglet Actions du depot).
# Pour partir d'une version Java precise :   ... -File publier.ps1 1.2.2 v1.2.2
param([Parameter(Mandatory)][string]$Version, [string]$VersionJava = 'HEAD')
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Invoke-Git { & git @args; if ($LASTEXITCODE -ne 0) { throw "git $($args[0]) a echoue" } }
if ($Version -notmatch '^\d{1,2}\.\d{1,2}(\.\d{1,2}){0,2}$') { throw "'$Version' n'est pas un numero de version (exemple : 1.2)" }
if (-not (Test-Path cle\joueurs.jks) -or -not (Test-Path cle\cle.properties)) { throw 'Le dossier cle est absent : sans lui, les joueurs ne pourraient pas installer cette version par-dessus.' }
if ((& git branch --show-current) -ne 'main') { throw 'Il faut etre sur la branche main.' }
if (& git status --porcelain) { throw 'Il reste des changements a committer : la version ne les contiendrait pas.' }
$dejala = & git ls-remote origin "refs/tags/v$Version" "refs/heads/publication/$Version"
if ($LASTEXITCODE -ne 0) { throw 'GitHub ne repond pas (ou le depot n''existe pas encore).' }
if ($dejala) { throw "La version $Version a deja ete publiee." }
$ancienne = (Get-Content version.txt -Raw).Trim()
if ([version]$Version -lt [version]$ancienne) { throw "$Version est plus vieille que $ancienne : les joueurs ne pourraient pas l'installer." }
if ($Version -ne $ancienne) {
    [IO.File]::WriteAllText("$PSScriptRoot\version.txt", $Version)
    Invoke-Git add version.txt
    Invoke-Git commit -q -m "Version $Version"
}
if (-not $env:JAVA_HOME) { $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr" }
# Le jeu Java tel qu'il est dans son dernier commit (ou dans la version demandee) : ce qui est en cours dans son dossier ne part pas chez les joueurs
$java = Join-Path $env:TEMP "zs2-java-$PID"
New-Item -ItemType Directory $java | Out-Null
try {
    Invoke-Git -C ..\zombie-shooter-2-java -c core.autocrlf=false archive --format=zip -o "$java\jeu.zip" $VersionJava code/src code/ressources
    New-Item -ItemType Directory "$java\jeu" | Out-Null
    & "$env:SystemRoot\System32\tar.exe" -xf "$java\jeu.zip" -C "$java\jeu"
    if ($LASTEXITCODE -ne 0) { throw 'La copie du jeu Java a echoue.' }
    Write-Host "Jeu Java : $(& git -C ..\zombie-shooter-2-java log -1 --format='%h %s' $VersionJava)"
    & .\gradlew.bat --no-daemon --offline -q "-Pjeu=$java\jeu\code" :app:assembleRelease
    if ($LASTEXITCODE -ne 0) { throw 'La fabrication a echoue. Rien n''est publie.' }
} finally { Remove-Item -Recurse -Force $java }
$apk = "$PSScriptRoot\app\build\outputs\apk\release\app-release.apk"
Copy-Item $apk "$PSScriptRoot\Zombie Shooter 2.apk"

# Une copie de travail a part : la branche des morceaux ne derange pas ce dossier
$atelier = Join-Path $env:TEMP "zs2-publication-$PID"
Invoke-Git worktree add -q --detach $atelier HEAD
try {
    New-Item -ItemType Directory "$atelier\paquet" | Out-Null
    $flux = [IO.File]::OpenRead($apk)
    try {
        $bloc = New-Object byte[] (40MB)
        for ($n = 1; ($lu = $flux.Read($bloc, 0, $bloc.Length)) -gt 0; $n++) {
            $sortie = [IO.File]::Create("$atelier\paquet\morceau-{0:d3}" -f $n)
            try { $sortie.Write($bloc, 0, $lu) } finally { $sortie.Dispose() }
        }
    } finally { $flux.Dispose() }
    $empreinte = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLower()
    [IO.File]::WriteAllText("$atelier\paquet\empreinte.txt", "$empreinte  Zombie-Shooter-2.apk`n")
    [IO.File]::WriteAllText("$atelier\paquet\.gitattributes", "* -text`n")
    Invoke-Git -C $atelier add paquet
    Invoke-Git -C $atelier commit -q -m "Paquet de la version $Version"
    Invoke-Git push -q origin main
    Invoke-Git -C $atelier push -q origin "HEAD:refs/heads/publication/$Version"
} finally { & git worktree remove --force $atelier }
Write-Host "Version $Version envoyee : GitHub la publie dans quelques minutes."
