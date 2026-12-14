# Publica uma nova versão do Z Launcher iOS no GitHub.
# O app instalado detecta a nova versão em Ajustes › Geral › Atualização de Software.
#
# Uso:  .\publicar-versao.ps1 -Versao 1.2.0 -Notas "O que mudou nesta versão"
param(
    [Parameter(Mandatory = $true)][string]$Versao,
    [string]$Notas = "Melhorias e correções."
)
$ErrorActionPreference = "Stop"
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

# 2. Compila o APK assinado
& .\gradlew.bat assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { throw "Falha na compilação" }
New-Item -ItemType Directory -Force dist | Out-Null
$apk = "dist\ZLauncherIOS-v$Versao.apk"
Copy-Item app\build\outputs\apk\release\app-release.apk $apk -Force

# 3. Envia o código e cria a release com o APK
git add -A
git commit -m "Versão $Versao"
git tag "v$Versao"
git push origin HEAD --tags
gh release create "v$Versao" $apk --title "Z Launcher iOS $Versao" --notes $Notas
Write-Host "Publicado! Os aparelhos verão a atualização em Ajustes › Geral › Atualização de Software."
