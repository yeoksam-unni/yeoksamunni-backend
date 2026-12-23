# 역삼언니 전체 실행 (윈도우): MySQL(3306) → AI 서버(8000) → Spring(8080) → 화면(5173)
# scripts\start.bat 을 더블클릭하면 실행돼요. 서버마다 창이 하나씩 열리고, 그 창을 닫으면 꺼져요.
# 처음 실행하면 AI 레포 받기, 파이썬 가상환경, 패키지, 얼굴 모델, GMS 키 저장까지 알아서 해요.
$ErrorActionPreference = 'Continue'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$ProgressPreference = 'SilentlyContinue'

$BE = Split-Path -Parent $PSScriptRoot
$ROOT = Split-Path -Parent $BE
$AI = Join-Path $ROOT 'yeoksamunni-AI'
$WEB = Join-Path $BE 'frontend'
$AI_REPO = 'https://github.com/yeoksam-unni/yeoksamunni-AI.git'
$MODEL_URL = 'https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/latest/face_landmarker.task'
$ARCFACE_URL = 'https://github.com/deepinsight/insightface/releases/download/v0.7/buffalo_l.zip'   # 연구·비상업용 라이선스

function Stop-Here($msg) { Write-Host ""; Write-Host "멈춤: $msg" -ForegroundColor Red; exit 1 }
function Test-Port($p) { [bool](Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) }
function Test-Url($u) { try { Invoke-WebRequest -UseBasicParsing -TimeoutSec 2 $u | Out-Null; $true } catch { $false } }
function Wait-For([scriptblock]$check, $sec) { for ($i = 0; $i -lt $sec; $i++) { if (& $check) { return $true }; Start-Sleep 1 }; $false }
function Has($cmd) { [bool](Get-Command $cmd -ErrorAction SilentlyContinue) }

# 0. 필요한 프로그램: 없으면 물어보고 winget(윈도우 기본 설치 도구)으로 설치
function Ask($msg) { $a = Read-Host "$msg [Y/n]"; return (-not $a) -or $a -match '^[yY]' }
function Refresh-Path { $env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User') }
function Install-Pkg($id, $label, $link) {
  if (-not (Ask "$label 이(가) 없어요. 설치할까요?")) { Stop-Here "$link 에서 $label 을(를) 설치하세요." }
  if (-not (Has 'winget')) { Stop-Here "winget이 없어요. $link 에서 $label 을(를) 설치하세요." }
  winget install -e --id $id --accept-source-agreements --accept-package-agreements
  if ($LASTEXITCODE -ne 0) { Stop-Here "$label 설치에 실패했어요. $link" }
  Refresh-Path
}
function Get-JavaVersion { if (-not (Has 'java')) { return 0 }; $v = (cmd /c 'java -version 2>&1' | Select-Object -First 1) -replace '.*version "(\d+).*', '$1'; if ($v -as [int]) { [int]$v } else { 0 } }

if ((Get-JavaVersion) -lt 25) { Install-Pkg 'EclipseAdoptium.Temurin.25.JDK' 'JDK 25' 'https://adoptium.net' }
if ((Get-JavaVersion) -lt 25) { Stop-Here 'JDK를 설치했지만 찾지 못했어요. 창을 닫고 start.bat을 다시 실행하세요.' }
if (-not (Has 'npm')) { Install-Pkg 'OpenJS.NodeJS.LTS' 'Node.js' 'https://nodejs.org' }
if (-not (Has 'git')) { Install-Pkg 'Git.Git' 'git' 'https://git-scm.com' }
if (-not (Has 'py')) { Install-Pkg 'Python.Python.3.12' 'Python 3.12' 'https://www.python.org' }
foreach ($c in 'npm', 'git', 'py') { if (-not (Has $c)) { Stop-Here "$c 을(를) 설치했지만 찾지 못했어요. 창을 닫고 start.bat을 다시 실행하세요." } }

# 1. MySQL: 켜진 MySQL이 있으면 그걸 쓰고, 없으면 Docker로 켬
# 설치된 MySQL 서비스가 꺼져 있으면 먼저 켜 봄 (관리자 권한이 필요할 수 있어요)
$svc = Get-Service -Name 'MySQL*' -ErrorAction SilentlyContinue | Where-Object Status -ne 'Running' | Select-Object -First 1
if (-not (Test-Port 3306) -and $svc) {
  Write-Host "MySQL($($svc.Name))을 켜요"
  try { Start-Service $svc.Name -ErrorAction Stop; Wait-For { Test-Port 3306 } 30 | Out-Null }
  catch { Write-Host '서비스를 켜지 못했어요. 작업 관리자 > 서비스에서 MySQL을 시작하거나, start.bat을 관리자 권한으로 실행하세요.' }
}
if (Test-Port 3306) { Write-Host 'MySQL: 켜져 있는 것을 써요 (ssafy/ssafy 계정이 있어야 해요)' }
else {
  if (-not (Has 'docker')) { Stop-Here 'MySQL이 꺼져 있어요. Docker Desktop을 설치하거나 MySQL을 켜고 다시 실행하세요.' }
  docker info *> $null
  if ($LASTEXITCODE -ne 0) {
    $dd = Join-Path $env:ProgramFiles 'Docker\Docker\Docker Desktop.exe'
    if (Test-Path $dd) { Start-Process $dd }
    Write-Host 'Docker를 켜는 중이에요'
    if (-not (Wait-For { docker info *> $null; $LASTEXITCODE -eq 0 } 120)) { Stop-Here 'Docker가 켜지지 않았어요.' }
  }
  Push-Location $BE; docker compose up -d mysql; $ok = $LASTEXITCODE -eq 0; Pop-Location
  if (-not $ok) { Stop-Here 'MySQL 컨테이너를 켜지 못했어요.' }
  Write-Host 'MySQL 준비 중'
  if (-not (Wait-For { (docker inspect -f '{{.State.Health.Status}}' yeoksam-mysql 2>$null) -eq 'healthy' } 120)) { Stop-Here 'MySQL이 준비되지 않았어요. docker compose logs mysql 로 확인하세요.' }
}

# 2. AI 레포 (백엔드 레포 옆 폴더)
if (-not (Test-Path (Join-Path $AI '.git'))) {
  Write-Host 'AI 레포를 받아요'
  git clone -q $AI_REPO $AI
  if ($LASTEXITCODE -ne 0) { Stop-Here 'AI 레포를 받지 못했어요.' }
}
Set-Location $AI

# 3. 파이썬 가상환경 (mediapipe는 3.9~3.12만 지원)
$VPY = Join-Path $AI '.venv\Scripts\python.exe'
if (-not (Test-Path $VPY)) {
  $made = $false
  if (Has 'py') {
    foreach ($v in '3.12', '3.11', '3.10', '3.9') { py "-$v" -m venv .venv 2>$null; if ($LASTEXITCODE -eq 0) { $made = $true; break } }
  }
  if (-not $made) { Stop-Here '파이썬 3.12가 필요해요. https://www.python.org 에서 설치하세요 (설치할 때 py launcher 체크).' }
}
$req = Join-Path $AI 'requirements-server.txt'
$mark = Join-Path $AI '.venv\installed.txt'
if (-not (Test-Path $mark) -or (Get-FileHash $req).Hash -ne (Get-FileHash $mark).Hash) {
  Write-Host 'AI 서버 패키지를 설치해요 (처음에는 몇 분 걸려요)'
  & $VPY -m pip install -q --upgrade pip
  & $VPY -m pip install -q -r $req
  if ($LASTEXITCODE -ne 0) { Stop-Here '패키지 설치에 실패했어요.' }
  Copy-Item $req $mark
}

# 4. 얼굴 인식 모델
$model = Join-Path $AI 'face_landmarker.task'
if (-not (Test-Path $model) -or (Get-Item $model).Length -eq 0) {
  Write-Host '얼굴 인식 모델을 받아요'
  try { Invoke-WebRequest -UseBasicParsing $MODEL_URL -OutFile "$model.tmp"; Move-Item -Force "$model.tmp" $model }
  catch { Stop-Here '모델을 받지 못했어요.' }
}

# 4-1. 닮은 연예인 모델 (ArcFace, 170MB라 git에 없음). 못 받아도 관상은 그대로 돼요
$arcface = Join-Path $AI 'arcface_r50.onnx'
if (-not (Test-Path $arcface)) {
  Write-Host '닮은 연예인 모델을 받아요 (약 280MB, 처음 한 번만)'
  $zip = Join-Path $env:TEMP 'buffalo_l.zip'
  try {
    Invoke-WebRequest -UseBasicParsing $ARCFACE_URL -OutFile $zip
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = [IO.Compression.ZipFile]::OpenRead($zip)
    try { [IO.Compression.ZipFileExtensions]::ExtractToFile(($archive.Entries | Where-Object Name -eq 'w600k_r50.onnx'), $arcface, $true) }
    finally { $archive.Dispose() }
  } catch { Write-Host '닮은 연예인 모델을 받지 못했어요. 관상은 되고, 닮은 연예인만 빠져요.' }
  Remove-Item $zip -ErrorAction SilentlyContinue
}

# 4-2. 챗봇 의미 검색 모델 (multilingual-e5-small, 약 135MB라 git에 없음). 못 받아도 챗봇은 키워드 검색으로 돼요
$e5 = Join-Path $AI 'models\multilingual-e5-small'
$e5files = @{ 'model_int8.onnx' = 'onnx/model_qint8_avx512_vnni.onnx'; 'tokenizer.json' = 'tokenizer.json' }
if (-not (Test-Path (Join-Path $e5 'model_int8.onnx')) -or -not (Test-Path (Join-Path $e5 'tokenizer.json'))) {
  Write-Host '챗봇 검색 모델을 받아요 (약 135MB, 처음 한 번만)'
  New-Item -ItemType Directory -Force $e5 | Out-Null
  try {
    foreach ($name in $e5files.Keys) {
      $out = Join-Path $e5 $name
      Invoke-WebRequest -UseBasicParsing "https://huggingface.co/intfloat/multilingual-e5-small/resolve/main/$($e5files[$name])" -OutFile "$out.tmp"
      Move-Item -Force "$out.tmp" $out
    }
  } catch { Write-Host '챗봇 검색 모델을 받지 못했어요. 챗봇은 키워드 검색으로 답해요.' }
}

# 5. GMS 키 (.env는 git에 올라가지 않음)
$envFile = Join-Path $AI '.env'
if (-not ((Test-Path $envFile) -and (Select-String -Quiet -Pattern '^GMS_KEY=.' $envFile))) {
  Write-Host ''
  $sec = Read-Host 'GMS 키를 붙여넣고 Enter (화면에 안 보여요. 나중에 하려면 그냥 Enter)' -AsSecureString
  $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
  $key = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
  [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
  if ($key) {
    [IO.File]::WriteAllText($envFile, "GMS_KEY=$key`nGMS_MODEL=claude-opus-5-5`nRAG_GMS_ENABLED=1`n", (New-Object Text.UTF8Encoding $false))
    Write-Host '저장했어요'
  }
  Remove-Variable key
}

# 인증번호를 보낼 Gmail (백엔드 폴더의 .env에 저장. git에 올라가지 않음)
$mailFile = Join-Path $BE '.env'
if (-not ((Test-Path $mailFile) -and (Select-String -Quiet -Pattern '^MAIL_PASSWORD=.' $mailFile))) {
  Write-Host ''
  $mail = Read-Host '회원가입 인증 메일을 보낼 Gmail 주소를 입력하고 Enter (나중에 하려면 그냥 Enter)'
  if ($mail) {
    $sec = Read-Host 'Gmail 앱 비밀번호 16자리를 붙여넣고 Enter (로그인 비밀번호 아님. 화면에 안 보여요)' -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    $appPw = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) -replace ' ', ''
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    if ($appPw) {
      [IO.File]::AppendAllText($mailFile, "MAIL_USERNAME=$mail`nMAIL_PASSWORD=$appPw`n", (New-Object Text.UTF8Encoding $false))
      Write-Host '저장했어요'
      Write-Host ''
      $mail2 = Read-Host '예비 Gmail도 등록할까요? (선택) 기본 Gmail이 막혔을 때만 써요. 주소를 입력하고 Enter (안 하려면 그냥 Enter)'
      if ($mail2) {
        $sec = Read-Host '예비 Gmail의 앱 비밀번호 16자리를 붙여넣고 Enter (화면에 안 보여요)' -AsSecureString
        $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
        $appPw = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) -replace ' ', ''
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
        if ($appPw) {
          [IO.File]::AppendAllText($mailFile, "MAIL2_USERNAME=$mail2`nMAIL2_PASSWORD=$appPw`n", (New-Object Text.UTF8Encoding $false))
          Write-Host '예비 Gmail도 저장했어요'
        }
      }
    }
    Remove-Variable appPw
  }
}
if ((Test-Path $mailFile) -and (Select-String -Quiet -Pattern '^MAIL_PASSWORD=.' $mailFile)) {
  foreach ($line in Get-Content $mailFile -Encoding UTF8) {
    if ($line -match '^(MAIL2?_USERNAME|MAIL2?_PASSWORD)=(.*)$') { Set-Item "env:$($Matches[1])" $Matches[2] }
  }
} else { Write-Host '메일 설정이 없어서 회원가입과 비밀번호 찾기는 안 돼요. 로그인과 둘러보기(게스트)는 돼요' }

# 크레딧 충전용 토스 테스트 키 (같은 .env에 저장). 둘 다 없으면 토스 개발 문서에 공개된 테스트 키를 넣음. 이미 있으면 건드리지 않음
# 누구나 쓰는 테스트 키라 실제 돈은 오가지 않음. 라이브 키는 여기에 넣지 말 것
# 예전 결제창 키(test_ck_, test_sk_)는 이제 쓸 수 없어서 주석으로 바꾸고, 아래에서 새 키를 넣음 (2026-12-24)
if ((Test-Path $mailFile) -and (Select-String -Quiet -Pattern '^TOSS_CLIENT_KEY=test_ck_' $mailFile) -and (Select-String -Quiet -Pattern '^TOSS_SECRET_KEY=test_sk_' $mailFile)) {
  $newEnv = [IO.File]::ReadAllText($mailFile) -replace '(?m)^(TOSS_(CLIENT|SECRET)_KEY=test_[cs]k_)', '# 예전 키 $1'
  [IO.File]::WriteAllText($mailFile, $newEnv, (New-Object Text.UTF8Encoding $false))
  Write-Host '예전 토스 테스트 키는 쓸 수 없어서 .env에 주석으로 남겼어요'
}
if (-not ((Test-Path $mailFile) -and (Select-String -Quiet -Pattern '^TOSS_(CLIENT|SECRET)_KEY=.' $mailFile))) {
  $gap = ''   # 마지막 줄에 줄바꿈이 없으면 이어 붙지 않게
  if ((Test-Path $mailFile) -and [IO.File]::ReadAllText($mailFile) -match '[^\n]\z') { $gap = "`n" }
  [IO.File]::AppendAllText($mailFile, "${gap}TOSS_CLIENT_KEY=test_gck_docs_Ovk5rk1EwkEbP0W43n07xlzm`nTOSS_SECRET_KEY=test_gsk_docs_OaPz8L5KdmQXkzRz3y47BMw6`n", (New-Object Text.UTF8Encoding $false))
  Write-Host '크레딧 충전용 토스 공개 테스트 키를 넣었어요'
}
if ((Select-String -Quiet -Pattern '^TOSS_CLIENT_KEY=.' $mailFile) -and (Select-String -Quiet -Pattern '^TOSS_SECRET_KEY=.' $mailFile)) {
  foreach ($line in Get-Content $mailFile -Encoding UTF8) {
    if ($line -match '^(TOSS_CLIENT_KEY|TOSS_SECRET_KEY)=(.*)$') { Set-Item "env:$($Matches[1])" $Matches[2] }
  }
} else { Write-Host '토스 키가 하나만 있어서 크레딧 충전은 안 돼요. .env의 TOSS_CLIENT_KEY와 TOSS_SECRET_KEY를 둘 다 채우거나 둘 다 지워 주세요' }

# 부위 나누기 기준 파일 (사진이라 git에 없음, 메신저로 받아 AI 폴더에 넣기). 없으면 얼굴 점으로 부위를 그림
$REF = 'IMG_3096'
$refFiles = "$REF.jpeg", "$REF.png", 'labelmap.txt' | ForEach-Object { Join-Path $AI $_ }
if (($refFiles | Where-Object { Test-Path $_ }).Count -eq 3) {
  # AI 코드가 읽는 CVAT 폴더 모양으로 맞춤 (reference_masks는 git에서 제외됨)
  $masks = Join-Path $AI 'reference_masks'
  New-Item -ItemType Directory -Force (Join-Path $masks 'SegmentationClass') | Out-Null
  Copy-Item -Force $refFiles[2] $masks
  Copy-Item -Force $refFiles[1] (Join-Path $masks 'SegmentationClass')
  $env:ENGINE_REFERENCE = "$REF.jpeg"
  $env:ENGINE_ANNOTATIONS = 'reference_masks'
} elseif (Test-Path (Join-Path $AI 'reference_masks\labelmap.txt')) {
  Write-Host 'reference_masks 폴더의 부위 기준 파일을 써요'   # AI 서버가 이 폴더를 알아서 찾음
} else { Write-Host "부위 기준 파일($REF.jpeg, $REF.png, labelmap.txt)이 없어서 얼굴 점으로 부위를 나눠요" }

# 6. 켜기 (서버마다 창이 하나씩 열려요)
if (Test-Port 8000) { Write-Host 'AI 서버: 이미 켜져 있어요' }
else {
  $env:ENGINE_KEY = 'local-dev-key'
  # MediaPipe는 한글이 들어간 절대 경로(바탕 화면 등)의 모델을 못 열어서, AI 폴더 기준 상대 경로로 넘김
  $env:ENGINE_MODEL = 'face_landmarker.task'
  if (Test-Path (Join-Path $AI 'selfie_multiclass.tflite')) { $env:ENGINE_SKIN_MODEL = 'selfie_multiclass.tflite' }
  Start-Process -WorkingDirectory $AI $VPY '-X utf8 -m uvicorn engine_server:app --port 8000'
}

if (Test-Port 8080) { Write-Host 'Spring: 이미 켜져 있어요' }
else {
  Write-Host 'Spring을 켜요 (처음에는 라이브러리를 받느라 몇 분 걸려요)'
  Start-Process -WorkingDirectory $BE cmd '/k mvnw.cmd spring-boot:run'
}

if (Test-Port 5173) { Write-Host '화면: 이미 켜져 있어요' }
else {
  Set-Location $WEB
  $lock = Join-Path $WEB 'package-lock.json'; $lockMark = Join-Path $WEB 'node_modules\.installed-lock'
  if (-not (Test-Path $lockMark) -or (Get-FileHash $lock).Hash -ne (Get-FileHash $lockMark).Hash) {
    npm install --no-fund --no-audit
    if ($LASTEXITCODE -ne 0) { Stop-Here '화면 설치에 실패했어요.' }
    Copy-Item $lock $lockMark
  }
  Start-Process -WorkingDirectory $WEB cmd '/k npm run dev'
}

Write-Host '켜지는 중...'
# AI 서버는 127.0.0.1에만 열려서 localhost(::1 먼저 시도)로 물으면 2초 안에 답을 못 받을 수 있음
if (Wait-For { Test-Url 'http://127.0.0.1:8000/health' } 90) { Write-Host 'AI 서버 켜짐 (8000)' } else { Write-Host 'AI 서버가 안 켜졌어요. AI 서버 창을 확인하세요' }
# 처음 실행은 라이브러리를 받느라 5분 넘게 걸릴 수 있음. 켜지기 전에 로그인하면 화면 창에 ECONNREFUSED가 떠요
if (Wait-For { Test-Url 'http://127.0.0.1:8080/api/health' } 600) { Write-Host 'Spring 켜짐 (8080)' } else { Write-Host 'Spring이 아직 안 켜졌어요. Spring 창에 Started ... 가 뜰 때까지 기다렸다가 로그인하세요' }
if (Wait-For { Test-Port 5173 } 30) { Write-Host '화면 켜짐 (5173)'; Start-Process 'http://localhost:5173' }
Write-Host '끄려면 열린 서버 창들을 닫으세요. MySQL은 docker compose down 으로 꺼요.'
