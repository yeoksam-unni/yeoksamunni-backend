# Used by mvnw.cmd: downloads the Maven version in .mvn/wrapper/maven-wrapper.properties once, prints the path to mvn.cmd
$ErrorActionPreference = 'Stop'
$base = Split-Path -Parent $PSScriptRoot
$line = Get-Content "$base\.mvn\wrapper\maven-wrapper.properties" | Where-Object { $_ -like 'distributionUrl=*' }
$url = $line -replace '^distributionUrl=', ''
$name = [IO.Path]::GetFileName($url) -replace '-bin\.zip$', ''
$m2 = if ($env:MAVEN_USER_HOME) { $env:MAVEN_USER_HOME } else { Join-Path $env:USERPROFILE '.m2' }
$dist = Join-Path $m2 "wrapper\dists\$name"
$mvn = Join-Path $dist "$name\bin\mvn.cmd"
if (-not (Test-Path $mvn)) {
  Write-Host "Downloading $name"
  New-Item -ItemType Directory -Force $dist | Out-Null
  $zip = Join-Path $env:TEMP "$name.zip"
  [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
  $ProgressPreference = 'SilentlyContinue'
  Invoke-WebRequest -UseBasicParsing $url -OutFile $zip
  Expand-Archive $zip -DestinationPath $dist -Force
  Remove-Item $zip
}
Write-Output $mvn
