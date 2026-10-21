param(
    [string]$RepoName = "gathin-tvhome-m3-launcher",
    [string]$RemoteUrl = ""
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

Write-Host "=====================================================" -ForegroundColor Cyan
Write-Host " Preparando repositorio Git para GitHub (Privado)" -ForegroundColor Cyan
Write-Host "=====================================================" -ForegroundColor Cyan

if (-not (Test-Path "$PSScriptRoot\.git")) {
    Write-Host "Inicializando repositorio Git en $PSScriptRoot..."
    git init
    git branch -M main
}

git add -A
$status = git status --porcelain
if ($status) {
    Write-Host "Creando commit con el código fuente y la documentación..."
    git commit -m "feat: Material Design 3 launcher upgrade, performance optimization & full docs"
} else {
    Write-Host "El repositorio ya tiene todos los cambios confirmados (commit al día)." -ForegroundColor Green
}

# Comprobar si GitHub CLI (gh) está instalado
$ghCmd = Get-Command gh -ErrorAction SilentlyContinue
if ($ghCmd) {
    Write-Host "GitHub CLI detectado. Creando y subiendo repositorio privado '$RepoName'..." -ForegroundColor Green
    gh repo create $RepoName --private --source=. --remote=origin --push
    exit 0
}

if ($RemoteUrl -ne "") {
    $existingOrigin = git remote | Where-Object { $_ -eq "origin" }
    if ($existingOrigin) {
        git remote set-url origin $RemoteUrl
    } else {
        git remote add origin $RemoteUrl
    }
    Write-Host "Subiendo cambios a $RemoteUrl (rama main)..." -ForegroundColor Green
    git push -u origin main
    Write-Host "¡Proyecto subido correctamente a GitHub!" -ForegroundColor Green
} else {
    Write-Host ""
    Write-Host "El repositorio Git local está listo en la rama 'main'." -ForegroundColor Yellow
    Write-Host "Para subirlo a tu cuenta de GitHub de forma PRIVADA:" -ForegroundColor Yellow
    Write-Host "  1. Crea un repositorio vacío y PRIVADO en: https://github.com/new (nombre sugerido: $RepoName)"
    Write-Host "  2. Ejecuta este comando indicando la URL de tu repositorio:"
    Write-Host "     .\publish-to-github.ps1 -RemoteUrl `"https://github.com/TU_USUARIO/$RepoName.git`"" -ForegroundColor Cyan
}
