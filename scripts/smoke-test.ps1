# Smoke test della demo SupplierOps.
#
# Verifica, senza dipendere da un URL pubblico specifico:
#   1. /actuator/health risponde 200 con status UP;
#   2. /v3/api-docs risponde 200 (springdoc attivo);
#   3. il login restituisce un access token;
#   4. una chiamata protetta (/auth/me) risponde 200;
#   5. i KPI per fornitore rispondono 200.
#
# Uso (nessun segreto nel repository; URL, utente e password sono obbligatori):
#   .\scripts\smoke-test.ps1 -BaseUrl https://supplierops-demo.onrender.com `
#       -Email buyer@demo.supplierops.example -Password 'Demo-Password-2026!'
#
# In locale:
#   .\scripts\smoke-test.ps1 -BaseUrl http://localhost:8080 `
#       -Email buyer@demo.supplierops.example -Password 'Demo-Password-2026!'
#
# Lo script non stampa mai il token né la password.

[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$BaseUrl,

    [Parameter(Mandatory = $true)]
    [string]$Email,

    [Parameter(Mandatory = $true)]
    [string]$Password
)

$ErrorActionPreference = 'Stop'
# Invoke-WebRequest stampa una barra di avanzamento: qui il risultato deve restare leggibile.
$ProgressPreference = 'SilentlyContinue'
$BaseUrl = $BaseUrl.TrimEnd('/')

Write-Host "Smoke test su $BaseUrl"

$health = Invoke-RestMethod -Method Get -Uri "$BaseUrl/actuator/health"
if ($health.status -ne 'UP') {
    throw "Health non UP: $($health.status)"
}
Write-Host "  health: OK ($($health.status))"

$apiDocs = Invoke-WebRequest -Method Get -Uri "$BaseUrl/v3/api-docs" -UseBasicParsing
if ($apiDocs.StatusCode -ne 200) {
    throw "api-docs inatteso: HTTP $($apiDocs.StatusCode)"
}
Write-Host "  api-docs: OK (HTTP $($apiDocs.StatusCode))"

$loginBody = @{ email = $Email; password = $Password } | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/v1/auth/login" `
    -ContentType 'application/json' -Body $loginBody
if ([string]::IsNullOrWhiteSpace($login.accessToken)) {
    throw "Login senza accessToken"
}
Write-Host "  login: OK"

$headers = @{ Authorization = "Bearer $($login.accessToken)" }
$me = Invoke-RestMethod -Method Get -Uri "$BaseUrl/api/v1/auth/me" -Headers $headers
if ([string]::IsNullOrWhiteSpace($me.email)) {
    throw "auth/me senza email"
}
Write-Host "  chiamata protetta: OK ($($me.email))"

$kpis = Invoke-RestMethod -Method Get `
    -Uri "$BaseUrl/api/v1/reports/suppliers?page=0&size=5&sort=supplierName,asc" `
    -Headers $headers
if ($null -eq $kpis.totalElements) {
    throw "KPI senza totalElements"
}
Write-Host "  KPI: OK ($($kpis.totalElements) fornitori)"

Write-Host "Smoke test superato."
