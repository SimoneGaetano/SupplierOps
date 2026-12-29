# Ricrea il container n8n locale con il profilo di modello scelto.
#
# I profili sono file locali `.env.n8n-<profilo>` nella radice del repository (esclusi da Git,
# come `.env`): contengono solo le variabili del modello/provider e la chiave API.
# Lo script legge anche `.env` per `SUPPLIEROPS_INTAKE_API_KEY` (se non è già nel profilo),
# ricrea il container con lo stesso volume e le stesse porte e aspetta che il workflow sia
# attivo. Non stampa mai chiavi API.
#
# Uso:
#   .\scripts\n8n-use.ps1 -Profile ollama
#   .\scripts\n8n-use.ps1 -Profile groq
#   .\scripts\n8n-use.ps1 -Profile anthropic
#   .\scripts\n8n-use.ps1 -EnvFile .\n8n-groq.env        # profilo con nome libero
#
# Esempio di `.env.n8n-groq` (API OpenAI compatibile, per esempio Groq o Gemini):
#   EXTRACTION_PROVIDER=openai
#   EXTRACTION_MODEL=openai/gpt-oss-120b
#   EXTRACTION_CLOUD_URL=https://api.groq.com/openai/v1/chat/completions
#   EXTRACTION_CLOUD_API_KEY=gsk_...
#
# Esempio di `.env.n8n-anthropic` (API compatibile Anthropic Messages, default `cloud`):
#   EXTRACTION_PROVIDER=cloud
#   EXTRACTION_MODEL=<modello>
#   EXTRACTION_CLOUD_URL=https://api.anthropic.com/v1/messages
#   EXTRACTION_CLOUD_API_KEY=sk-ant-...
#
# Per Ollama basta `EXTRACTION_PROVIDER=ollama`, `EXTRACTION_MODEL=<modello>` e
# `OLLAMA_URL` (default `http://host.docker.internal:11434`).

[CmdletBinding()]
param(
    [string]$Profile,

    [string]$EnvFile,

    [string]$ContainerName = 'supplierops-n8n',

    [string]$Image = 'supplierops-n8n:local',

    [int]$Port = 5680,

    [string]$Volume = 'supplierops-n8n-data'
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

if ([string]::IsNullOrWhiteSpace($EnvFile) -and [string]::IsNullOrWhiteSpace($Profile)) {
    throw 'Indica -Profile <ollama|groq|anthropic|...> oppure -EnvFile <file>.'
}

$root = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($EnvFile)) {
    $EnvFile = Join-Path $root ".env.n8n-$Profile"
}
if (-not (Test-Path -LiteralPath $EnvFile)) {
    throw "File di profilo non trovato: $EnvFile. Creane uno con le variabili EXTRACTION_* (vedi commento in cima a questo script)."
}

function Read-EnvFile {
    param([string]$Path)
    $values = [ordered]@{}
    if (-not (Test-Path -LiteralPath $Path)) {
        return $values
    }
    foreach ($line in Get-Content -LiteralPath $Path) {
        $trimmed = $line.Trim()
        if ($trimmed.Length -eq 0 -or $trimmed.StartsWith('#')) {
            continue
        }
        $separator = $trimmed.IndexOf('=')
        if ($separator -lt 1) {
            continue
        }
        $key = $trimmed.Substring(0, $separator).Trim()
        $value = $trimmed.Substring($separator + 1).Trim()
        if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        $values[$key] = $value
    }
    return $values
}

$profileValues = Read-EnvFile -Path $EnvFile
$appValues = Read-EnvFile -Path (Join-Path $root '.env')

$envVars = [ordered]@{
    WEBHOOK_URL          = "http://localhost:$Port/"
    N8N_HOST             = 'localhost'
    N8N_PROTOCOL         = 'http'
    N8N_SECURE_COOKIE    = 'false'
    SUPPLIEROPS_BASE_URL = 'http://host.docker.internal:8080'
}

if ($appValues.Contains('SUPPLIEROPS_INTAKE_API_KEY') -and -not [string]::IsNullOrWhiteSpace($appValues['SUPPLIEROPS_INTAKE_API_KEY'])) {
    $envVars['SUPPLIEROPS_INTAKE_API_KEY'] = $appValues['SUPPLIEROPS_INTAKE_API_KEY']
}
foreach ($key in $profileValues.Keys) {
    $envVars[$key] = $profileValues[$key]
}

if (-not $envVars.Contains('EXTRACTION_PROVIDER') -or [string]::IsNullOrWhiteSpace($envVars['EXTRACTION_PROVIDER'])) {
    $envVars['EXTRACTION_PROVIDER'] = 'cloud'
}
$provider = $envVars['EXTRACTION_PROVIDER'].Trim().ToLowerInvariant()
if ($provider -notin @('ollama', 'openai', 'cloud')) {
    throw "EXTRACTION_PROVIDER non valido: '$provider' (ammessi: ollama, openai, cloud)."
}
$envVars['EXTRACTION_PROVIDER'] = $provider

if (-not $envVars.Contains('EXTRACTION_MODEL') -or [string]::IsNullOrWhiteSpace($envVars['EXTRACTION_MODEL']) -or $envVars['EXTRACTION_MODEL'] -match '[<>]') {
    throw "EXTRACTION_MODEL mancante o ancora segnaposto nel profilo $EnvFile."
}
if ($provider -eq 'ollama') {
    if (-not $envVars.Contains('OLLAMA_URL') -or [string]::IsNullOrWhiteSpace($envVars['OLLAMA_URL'])) {
        $envVars['OLLAMA_URL'] = 'http://host.docker.internal:11434'
    }
} else {
    if (-not $envVars.Contains('EXTRACTION_CLOUD_URL') -or [string]::IsNullOrWhiteSpace($envVars['EXTRACTION_CLOUD_URL']) -or $envVars['EXTRACTION_CLOUD_URL'] -match '[<>]') {
        throw "EXTRACTION_CLOUD_URL mancante o ancora segnaposto nel profilo $EnvFile."
    }
    if (-not $envVars.Contains('EXTRACTION_CLOUD_API_KEY') -or [string]::IsNullOrWhiteSpace($envVars['EXTRACTION_CLOUD_API_KEY']) -or $envVars['EXTRACTION_CLOUD_API_KEY'] -match '[<>]') {
        throw "EXTRACTION_CLOUD_API_KEY mancante o ancora segnaposto nel profilo $EnvFile."
    }
}
if (-not $envVars.Contains('SUPPLIEROPS_INTAKE_API_KEY') -or [string]::IsNullOrWhiteSpace($envVars['SUPPLIEROPS_INTAKE_API_KEY'])) {
    throw "SUPPLIEROPS_INTAKE_API_KEY mancante: mettila in .env (come per l'applicazione) oppure nel profilo."
}

$imageCheck = & docker image inspect $Image 2>$null
if ($LASTEXITCODE -ne 0) {
    throw "Immagine Docker '$Image' non trovata: costruiscila con 'docker build --no-cache -t $Image -f n8n/Dockerfile n8n'."
}

$existing = & docker ps -a --filter "name=^/${ContainerName}$" --format '{{.Names}}'
if ($LASTEXITCODE -ne 0) {
    throw 'Docker non risponde: verifica che Docker Desktop sia avviato.'
}
if ($existing) {
    Write-Host "Container $ContainerName gia' presente: lo ricreo (il volume $Volume con workflow e dati resta)."
    & docker rm -f $ContainerName | Out-Null
}

$dockerArgs = @('run', '-d', '--name', $ContainerName, '-p', "${Port}:10000", '-v', "${Volume}:/home/node/.n8n")
foreach ($key in $envVars.Keys) {
    $dockerArgs += @('-e', "$key=$($envVars[$key])")
}
$dockerArgs += $Image
& docker @dockerArgs | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw "Avvio del container $ContainerName non riuscito."
}

$activated = $false
$deadline = (Get-Date).AddSeconds(90)
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    $running = (& docker inspect -f '{{.State.Running}}' $ContainerName 2>$null)
    if ($running -ne 'true') {
        throw "Il container $ContainerName si e' fermato durante l'avvio: controlla 'docker logs $ContainerName'."
    }
    $logs = (& docker logs $ContainerName 2>&1 | Out-String)
    if ($logs -match 'Activated workflow') {
        $activated = $true
        break
    }
}

$label = if ($Profile) { $Profile } else { $EnvFile }
if (-not $activated) {
    throw "Workflow non attivato entro 90 secondi: controlla 'docker logs $ContainerName'."
}

Write-Host "n8n avviato con il profilo '$label': provider $provider, modello $($envVars['EXTRACTION_MODEL'])"
Write-Host "  webhook: http://localhost:$Port/webhook/intake-offerta-webhook"
Write-Host "  form:    http://localhost:$Port/form/intake-offerta"
