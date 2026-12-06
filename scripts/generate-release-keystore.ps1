# Generates a release keystore for signing FAJR CHAMPIONS APK and AAB.
# Usage (PowerShell): .\scripts\generate-release-keystore.ps1

New-Item -ItemType Directory -Force -Path "keystore" | Out-Null

$keystorePath = "keystore\fajr-champions-release.jks"
if (Test-Path $keystorePath) {
    Write-Host "Keystore already exists at $keystorePath"
    exit 0
}

keytool -genkeypair -v `
    -keystore $keystorePath `
    -alias fajr_champions_release `
    -keyalg RSA `
    -keysize 2048 `
    -validity 10000

Write-Host ""
Write-Host "Keystore created at $keystorePath"
Write-Host "Next: copy keystore.properties.example to keystore.properties and fill in your passwords."
