param(
    [Parameter(Mandatory = $true)]
    [string]$DataRoot,
    [string]$MySqlBase = 'C:\Program Files\MySQL\MySQL Server 5.7',
    [string]$PropertiesFile = (Join-Path $PSScriptRoot 'config\db-test.properties')
)

$ErrorActionPreference = 'Stop'
$server = Join-Path $MySqlBase 'bin\mysqld.exe'
$client = Join-Path $MySqlBase 'bin\mysql.exe'
$project = $PSScriptRoot
$propertiesFile = [System.IO.Path]::GetFullPath($PropertiesFile)
$dataRootPath = [System.IO.Path]::GetFullPath($DataRoot)
$dataDir = Join-Path $dataRootPath 'data'
$serverProcess = $null
$completed = $false
$originalMysqlPassword = $env:MYSQL_PWD

if (!(Test-Path -LiteralPath $server -PathType Leaf) -or !(Test-Path -LiteralPath $client -PathType Leaf)) {
    throw 'MySQL server and client binaries are required in the specified installation.'
}
if (Test-Path -LiteralPath $dataRootPath) {
    throw 'The isolated data directory already exists; refusing to reuse it.'
}
if (Test-Path -LiteralPath $propertiesFile) {
    throw 'The test credentials file already exists; refusing to overwrite it.'
}
& git -C $project check-ignore -q -- $propertiesFile
if ($LASTEXITCODE -ne 0) {
    throw 'The test credentials file must be ignored by Git before setup.'
}

function New-Password {
    $bytes = New-Object byte[] 24
    $random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    return [Convert]::ToBase64String($bytes).Replace('+', 'A').Replace('/', 'B')
}

function Set-PrivateDirectory([string]$Path) {
    $identity = [System.Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = Get-Acl -LiteralPath $Path
    $acl.SetAccessRuleProtection($true, $false)
    $acl.SetOwner($identity)
    $rule = New-Object System.Security.AccessControl.FileSystemAccessRule(
        $identity, 'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow')
    $acl.AddAccessRule($rule)
    Set-Acl -LiteralPath $Path -AclObject $acl
}

function Invoke-MySql([string]$User, [string]$Password, [string]$Sql, [bool]$Expired = $false) {
    $ErrorActionPreference = 'Continue'
    $env:MYSQL_PWD = $Password
    $arguments = @('--no-defaults', '--protocol=TCP', '--host=127.0.0.1',
        "--port=$port", "--user=$User", '--batch', '--skip-column-names')
    if ($Expired) { $arguments += '--connect-expired-password' }
    $result = @($Sql | & $client @arguments 2> (Join-Path $dataRootPath 'client-error.log'))
    return @{ ExitCode = $LASTEXITCODE; Output = $result }
}

try {
    New-Item -ItemType Directory -Path $dataRootPath -ErrorAction Stop | Out-Null
    Set-PrivateDirectory $dataRootPath
    New-Item -ItemType Directory -Path $dataDir -ErrorAction Stop | Out-Null

    $listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, 0)
    try {
        $listener.Start()
        $port = $listener.LocalEndpoint.Port
    } finally {
        $listener.Stop()
    }
    if ($port -eq 3307) { throw 'Refusing to use the existing application database port.' }

    $initializationLog = Join-Path $dataRootPath 'initialization.log'
    & $server --no-defaults "--basedir=$MySqlBase" "--datadir=$dataDir" `
        --initialize "--log-error=$initializationLog" *> $null
    if ($LASTEXITCODE -ne 0) { throw 'MySQL initialization failed; inspect the protected initialization log.' }
    $line = @(Get-Content -LiteralPath $initializationLog | Where-Object {
        $_ -match 'temporary password is generated for root@localhost: '
    })
    if ($line.Count -ne 1 -or $line[0] -notmatch 'temporary password is generated for root@localhost: (.+)$') {
        throw 'MySQL did not report one temporary root password.'
    }
    Write-Output 'Initialized a new isolated MySQL data directory.'
    $temporaryPassword = $matches[1].Trim()
    $rootPassword = New-Password
    $testPassword = New-Password

    $arguments = @('--no-defaults', ('--basedir="{0}"' -f $MySqlBase),
        ('--datadir="{0}"' -f $dataDir), '--bind-address=127.0.0.1',
        "--port=$port", ('--log-error="{0}"' -f (Join-Path $dataRootPath 'server.log')))
    if ([System.Diagnostics.FileVersionInfo]::GetVersionInfo($server).FileMajorPart -ge 8) {
        $arguments += '--mysqlx=0'
    }
    $serverProcess = Start-Process -FilePath $server -ArgumentList $arguments -PassThru `
        -RedirectStandardOutput (Join-Path $dataRootPath 'server-stdout.log') `
        -RedirectStandardError (Join-Path $dataRootPath 'server-stderr.log')
    $deadline = (Get-Date).AddSeconds(60)
    do {
        Start-Sleep -Milliseconds 500
        $serverProcess.Refresh()
        if ($serverProcess.HasExited) { throw 'The isolated MySQL server exited during startup.' }
        $listening = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
            Where-Object { $_.LocalAddress -eq '127.0.0.1' } |
            Where-Object {
                $owner = Get-CimInstance Win32_Process -Filter "ProcessId=$($_.OwningProcess)"
                $owner -and ($owner.ProcessId -eq $serverProcess.Id -or
                    $owner.ParentProcessId -eq $serverProcess.Id) -and
                    $owner.CommandLine -and $owner.CommandLine.Contains($dataDir)
            }
    } until ($listening -or (Get-Date) -ge $deadline)
    if (!$listening -or $listening.LocalAddress -ne '127.0.0.1') {
        throw 'The isolated MySQL server did not start on the expected loopback port.'
    }
    Write-Output 'Isolated MySQL is listening on loopback.'

    $result = Invoke-MySql 'root' $temporaryPassword `
        "ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPassword';" $true
    if ($result.ExitCode -ne 0) { throw 'Could not set the isolated root password.' }
    Remove-Item -LiteralPath $initializationLog
    Write-Output 'Configured isolated root authentication.'
    $result = Invoke-MySql 'root' $rootPassword @"
CREATE DATABASE IF NOT EXISTS ``test``;
CREATE DATABASE ``blogger``;
CREATE USER 'postponement_test'@'127.0.0.1' IDENTIFIED BY '$testPassword';
GRANT ALL PRIVILEGES ON ``test``.* TO 'postponement_test'@'127.0.0.1';
"@
    if ($result.ExitCode -ne 0) { throw 'Could not create isolated test database and account.' }
    Write-Output 'Created the isolated test database and account.'

    $result = Invoke-MySql 'postponement_test' $testPassword 'USE test; SELECT DATABASE(); SHOW GRANTS;'
    if ($result.ExitCode -ne 0 -or $result.Output.Count -ne 3 -or $result.Output[0] -ne 'test' -or
        $result.Output[1] -notmatch '^GRANT USAGE ON \*\.\* TO ' -or
        $result.Output[2] -notmatch '^GRANT ALL PRIVILEGES ON `test`\.\* TO ') {
        throw 'The test account connection or grants did not match the expected restricted scope.'
    }
    $result = Invoke-MySql 'postponement_test' $testPassword 'USE blogger;'
    $errorText = Get-Content -LiteralPath (Join-Path $dataRootPath 'client-error.log') -Raw
    if ($result.ExitCode -eq 0 -or $errorText -notmatch 'ERROR 1044\b') {
        throw 'The test account isolation canary did not return the expected access-denied error.'
    }
    $result = Invoke-MySql 'postponement_test' $testPassword 'SELECT * FROM mysql.user LIMIT 1;'
    $errorText = Get-Content -LiteralPath (Join-Path $dataRootPath 'client-error.log') -Raw
    if ($result.ExitCode -eq 0 -or $errorText -notmatch 'ERROR (1044|1142)\b') {
        throw 'The account-data check did not return the expected access-denied error.'
    }

    $configDir = Split-Path -Parent $propertiesFile
    if (!(Test-Path -LiteralPath $configDir)) {
        New-Item -ItemType Directory -Path $configDir -ErrorAction Stop | Out-Null
    }
    $identity = [System.Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = New-Object System.Security.AccessControl.FileSecurity
    $acl.SetAccessRuleProtection($true, $false)
    $acl.SetOwner($identity)
    $acl.AddAccessRule((New-Object System.Security.AccessControl.FileSystemAccessRule(
        $identity, 'FullControl', 'Allow')))
    $file = [System.IO.FileStream]::new($propertiesFile, [System.IO.FileMode]::CreateNew,
        [System.Security.AccessControl.FileSystemRights]::Write, [System.IO.FileShare]::None,
        4096, [System.IO.FileOptions]::None, $acl)
    try {
        $content = "jdbc.driverClassName=com.mysql.cj.jdbc.Driver`njdbc.url=jdbc:mysql://127.0.0.1:${port}/test?useInformationSchema=true&nullCatalogMeansCurrent=true`njdbc.username=postponement_test`njdbc.password=$testPassword`n"
        $bytes = (New-Object System.Text.UTF8Encoding($false)).GetBytes($content)
        $file.Write($bytes, 0, $bytes.Length)
    } finally {
        $file.Dispose()
    }

    $completed = $true
    Write-Output "Isolated MySQL is running on 127.0.0.1:$port (listener PID $($listening.OwningProcess))."
    Write-Output 'The test account connected to test; access to blogger and mysql.user was denied.'
    Write-Output "Credentials are in $propertiesFile; no application configuration was accessed."
    $env:MYSQL_PWD = $originalMysqlPassword
    $temporaryPassword = $null
    $rootPassword = $null
    $testPassword = $null
    $content = $null
    Wait-Process -Id $serverProcess.Id
} finally {
    $env:MYSQL_PWD = $originalMysqlPassword
    $temporaryPassword = $null
    $rootPassword = $null
    $testPassword = $null
    $content = $null
    if (!$completed -and $serverProcess) {
        $children = Get-CimInstance Win32_Process -Filter "ParentProcessId=$($serverProcess.Id)" |
            Where-Object { $_.Name -eq 'mysqld.exe' -and $_.CommandLine -and $_.CommandLine.Contains($dataDir) }
        foreach ($child in $children) { Stop-Process -Id $child.ProcessId }
        $serverProcess.Refresh()
        if (!$serverProcess.HasExited) { Stop-Process -Id $serverProcess.Id }
    }
}
