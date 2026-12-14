# Publica uma nova versão do Z Launcher iOS no GitHub.
# O app instalado detecta a nova versão em Ajustes › Geral › Atualização de Software.
#
# Uso:  .\publicar-versao.ps1 -Versao 1.2.0 -Notas "O que mudou nesta versão"
param(
    [Parameter(Mandatory = $true)][string]$Versao,
    [string]$Notas = "Melhorias e correções."
)
$ErrorActionPreference = "Continue"
function Check($msg) { if ($LASTEXITCODE -ne 0) { throw $msg } }
Set-Location $PSScriptRoot

if (-not (Test-Path "keystore.properties")) {
    throw "keystore.properties não encontrado. Copie de $env:USERPROFILE\.zlauncher\keystore.properties"
}

# 1. Sobe o número da versão
$props = @{}
Get-Content version.properties | ForEach-Object { $k, $v = $_ -split '=', 2; if ($k) { $props[$k.Trim()] = $v.Trim() } }
$code = [int]$props["versionCode"] + 1
"versionCode=$code`nversionName=$Versao" | Out-File -Encoding ascii version.properties
Write-Host "Versão $Versao (código $code)"

# 2. Compila as duas edições assinadas
& .\gradlew.bat assembleCompletoRelease assembleLiteRelease --console=plain
if ($LASTEXITCODE -ne 0) { throw "Falha na compilação" }
New-Item -ItemType Directory -Force dist | Out-Null
$apk = "dist\ZLauncherIOS-v$Versao.apk"
$apkLite = "dist\ZLauncherIOS-Lite-v$Versao.apk"
Copy-Item app\build\outputs\apk\completo\release\app-completo-release.apk $apk -Force
Copy-Item app\build\outputs\apk\lite\release\app-lite-release.apk $apkLite -Force

# 3. Envia o código e cria a release com o APK
git add -A 2>$null
git commit -q -m "Versão $Versao"; Check "Falha no commit"
git tag "v$Versao"; Check "Falha ao criar a tag"
git push -q origin HEAD --tags 2>$null; Check "Falha ao enviar ao GitHub"
# A edição Completa vai primeiro (versões antigas pegam o primeiro APK da lista)
gh release create "v$Versao" $apk $apkLite --title "Z Launcher iOS $Versao" --notes $Notas; Check "Falha ao criar a release"
Write-Host "Publicado! Os aparelhos verão a atualização em Ajustes › Geral › Atualização de Software."
