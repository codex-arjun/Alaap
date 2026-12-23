# Starts the Alaap backend locally using persistent H2 storage (no Docker/Postgres/Redis needed).
# Loads secrets from .env without printing them.
Get-Content "f:\antig(projects)\Alaap\.env" | ForEach-Object {
    if ($_ -match '^\s*([^#=\s]+)\s*=\s*(.*)\s*$') {
        $name = $matches[1]
        $val = $matches[2]
        [Environment]::SetEnvironmentVariable($name, $val, "Process")
    }
}
Set-Location "f:\antig(projects)\Alaap\backend"
java -jar "f:\antig(projects)\Alaap\backend\target\alaap-backend-1.0.0.jar" --spring.profiles.active=local --server.port=8090
