#!/bin/bash
# 역삼언니 전체 실행 (맥): MySQL(3306) → AI 서버(8000) → Spring(8080) → 화면(5173)
# 처음 실행하면 AI 레포 받기, 파이썬 가상환경, 패키지, 얼굴 모델, GMS 키 저장까지 알아서 함
# 끄기: 이 창에서 Ctrl+C (MySQL 컨테이너는 계속 켜져 있음: docker compose down 으로 끄기)
cd "$(dirname "$0")/.." || exit 1
BE="$(pwd)"
ROOT="$(dirname "$BE")"
AI="$ROOT/yeoksamunni-AI"
WEB="$BE/frontend"
LOG="$BE/target/spring.log"
AI_REPO="https://github.com/yeoksam-unni/yeoksamunni-AI.git"
MODEL_URL="https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/latest/face_landmarker.task"
export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
[ -s "$HOME/.nvm/nvm.sh" ] && . "$HOME/.nvm/nvm.sh"

stop() { echo; echo "멈춤: $1"; read -r -p "Enter를 누르면 닫아요 "; exit 1; }
# 포트에 직접 접속해 봄 (lsof는 다른 사용자로 도는 MySQL을 못 봐서 쓰지 않음)
used() { nc -z -G 1 127.0.0.1 "$1" >/dev/null 2>&1 || (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }
wait_for() { for _ in $(seq "$2"); do eval "$1" && return 0; sleep 1; done; return 1; }

# 0. 필요한 프로그램: 없으면 물어보고 Homebrew로 설치
ask() { read -r -p "$1 [Y/n] " a; [ -z "$a" ] || [ "$a" = y ] || [ "$a" = Y ]; }
need_brew() {
  command -v brew >/dev/null && return 0
  ask "Homebrew(맥 프로그램 설치 도구)가 필요해요. 설치할까요? (맥 비밀번호를 물어봐요)" || stop "https://brew.sh 에서 Homebrew를 설치하고 다시 실행하세요."
  /bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)" || stop "Homebrew 설치에 실패했어요."
  eval "$(/opt/homebrew/bin/brew shellenv 2>/dev/null || /usr/local/bin/brew shellenv)"
}
java_ok() {
  JH="$(/usr/libexec/java_home -v 25+ 2>/dev/null)" && export JAVA_HOME="$JH" && export PATH="$JAVA_HOME/bin:$PATH"
  JV="$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)"
  [ "${JV:-0}" -ge 25 ] 2>/dev/null
}
if ! java_ok; then
  ask "JDK 25가 없어요. 설치할까요?" || stop "https://adoptium.net 에서 Temurin 25를 설치하세요."
  need_brew; brew install --cask temurin@25 || brew install --cask temurin || stop "JDK 설치에 실패했어요."
  java_ok || stop "JDK를 설치했지만 찾지 못했어요. 터미널을 새로 열고 다시 실행하세요."
fi
if ! command -v npm >/dev/null; then
  ask "Node.js가 없어요. 설치할까요?" || stop "https://nodejs.org 에서 Node.js 22를 설치하세요."
  need_brew; brew install node || stop "Node.js 설치에 실패했어요."
fi
if ! command -v git >/dev/null; then
  ask "git이 없어요. 설치할까요?" || stop "터미널에서 xcode-select --install 을 실행하세요."
  need_brew; brew install git || stop "git 설치에 실패했어요."
fi

# brew로 설치한 MySQL이 꺼져 있으면 먼저 켜 봄
if ! used 3306 && command -v brew >/dev/null; then
  SVC="$(brew services list 2>/dev/null | awk '/^mysql/ {print $1; exit}')"
  [ -n "$SVC" ] && { echo "MySQL($SVC)을 켜요"; brew services start "$SVC" >/dev/null; wait_for "used 3306" 30; }
fi
if used 3306; then echo "MySQL: 켜져 있는 것을 써요 (ssafy/ssafy 계정이 있어야 해요)"
else
  command -v docker >/dev/null || stop "MySQL이 꺼져 있어요. 시스템 설정 맨 아래 MySQL에서 Start를 누르거나, Docker Desktop을 설치한 뒤 다시 실행하세요."
  docker info >/dev/null 2>&1 || { open -a Docker 2>/dev/null; echo "Docker를 켜는 중이에요"; wait_for "docker info >/dev/null 2>&1" 90 || stop "Docker가 켜지지 않았어요."; }
  docker compose up -d mysql || stop "MySQL 컨테이너를 켜지 못했어요."
  echo "MySQL 준비 중"
  wait_for '[ "$(docker inspect -f {{.State.Health.Status}} yeoksam-mysql 2>/dev/null)" = healthy ]' 120 || stop "MySQL이 준비되지 않았어요. docker compose logs mysql 로 확인하세요."
fi

# 2. AI 레포 (주미님 레포, 백엔드 레포 옆 폴더)
[ -d "$AI/.git" ] || { echo "AI 레포를 받아요"; git clone -q "$AI_REPO" "$AI" || stop "AI 레포를 받지 못했어요."; }

# 3. 파이썬 가상환경 (mediapipe는 3.9~3.12만 지원)
cd "$AI" || stop "yeoksamunni-AI 폴더가 없어요."
if [ ! -x .venv/bin/python ]; then
  PY=""
  for v in 3.12 3.11 3.10 3.9; do command -v "python$v" >/dev/null && { PY="python$v"; break; }; done
  if [ -z "$PY" ]; then
    command -v brew >/dev/null || stop "파이썬 3.12가 필요해요. https://www.python.org 에서 설치하세요."
    echo "파이썬 3.12를 설치해요"; brew install python@3.12 || stop "파이썬 설치에 실패했어요."; PY="python3.12"
  fi
  "$PY" -m venv .venv || stop "가상환경을 만들지 못했어요."
fi
if ! cmp -s requirements-server.txt .venv/installed.txt; then
  echo "AI 서버 패키지를 설치해요 (처음에는 몇 분 걸려요)"
  .venv/bin/python -m pip install -q --upgrade pip
  .venv/bin/python -m pip install -q -r requirements-server.txt || stop "패키지 설치에 실패했어요."
  cp requirements-server.txt .venv/installed.txt
fi

# 4. 얼굴 인식 모델
if [ ! -s face_landmarker.task ]; then
  echo "얼굴 인식 모델을 받아요"
  curl -fL --progress-bar -o face_landmarker.tmp "$MODEL_URL" && mv face_landmarker.tmp face_landmarker.task || stop "모델을 받지 못했어요."
fi

# 5. GMS 키 (.env는 git에 올라가지 않음)
if ! grep -q '^GMS_KEY=.' .env 2>/dev/null; then
  echo; echo "GMS 키를 붙여넣고 Enter (화면에는 안 보여요. 나중에 하려면 그냥 Enter)"
  read -r -s KEY; echo
  if [ -n "$KEY" ]; then
    (umask 077; printf 'GMS_KEY=%s\nGMS_MODEL=claude-opus-5-5\nRAG_GMS_ENABLED=1\n' "$KEY" > .env); echo "저장했어요"
  fi
  unset KEY
fi

# 인증번호를 보낼 Gmail (백엔드 폴더의 .env에 저장. git에 올라가지 않음)
if ! grep -q '^MAIL_PASSWORD=.' "$BE/.env" 2>/dev/null; then
  echo; echo "회원가입 인증 메일을 보낼 Gmail 주소를 입력하고 Enter (나중에 하려면 그냥 Enter)"
  read -r MAIL
  if [ -n "$MAIL" ]; then
    echo "Gmail 앱 비밀번호 16자리를 붙여넣고 Enter (로그인 비밀번호 아님. 화면에는 안 보여요)"
    read -r -s APP_PW; echo
    if [ -n "$APP_PW" ]; then
      (umask 077; printf 'MAIL_USERNAME=%s\nMAIL_PASSWORD=%s\n' "$MAIL" "${APP_PW// /}" >> "$BE/.env"); echo "저장했어요"
      echo; echo "예비 Gmail도 등록할까요? (선택) 기본 Gmail이 막혔을 때만 써요. 주소를 입력하고 Enter (안 하려면 그냥 Enter)"
      read -r MAIL
      if [ -n "$MAIL" ]; then
        echo "예비 Gmail의 앱 비밀번호 16자리를 붙여넣고 Enter (화면에는 안 보여요)"
        read -r -s APP_PW; echo
        if [ -n "$APP_PW" ]; then
          (umask 077; printf 'MAIL2_USERNAME=%s\nMAIL2_PASSWORD=%s\n' "$MAIL" "${APP_PW// /}" >> "$BE/.env"); echo "예비 Gmail도 저장했어요"
        fi
      fi
    fi
    unset APP_PW
  fi
fi
if grep -q '^MAIL_PASSWORD=.' "$BE/.env" 2>/dev/null; then
  MAIL_USERNAME="$(sed -n 's/^MAIL_USERNAME=//p' "$BE/.env" | tail -n 1)"
  MAIL_PASSWORD="$(sed -n 's/^MAIL_PASSWORD=//p' "$BE/.env" | tail -n 1)"
  MAIL2_USERNAME="$(sed -n 's/^MAIL2_USERNAME=//p' "$BE/.env" | tail -n 1 | tr -d '\r')"
  MAIL2_PASSWORD="$(sed -n 's/^MAIL2_PASSWORD=//p' "$BE/.env" | tail -n 1 | tr -d '\r')"
  export MAIL_USERNAME MAIL_PASSWORD MAIL2_USERNAME MAIL2_PASSWORD
else echo "메일 설정이 없어서 회원가입과 비밀번호 찾기는 안 돼요. 로그인과 둘러보기(게스트)는 돼요"
fi

# 크레딧 충전용 토스 테스트 키 (같은 .env에 저장). 둘 다 없으면 토스 개발 문서에 공개된 테스트 키를 넣음. 이미 있으면 건드리지 않음
# 누구나 쓰는 테스트 키라 실제 돈은 오가지 않음. 라이브 키는 여기에 넣지 말 것
# 예전 결제창 키(test_ck_, test_sk_)는 이제 쓸 수 없어서 주석으로 바꾸고, 아래에서 새 키를 넣음 (2026-12-24)
if grep -q '^TOSS_CLIENT_KEY=test_ck_' "$BE/.env" 2>/dev/null && grep -q '^TOSS_SECRET_KEY=test_sk_' "$BE/.env"; then
  NEW_ENV="$(sed -E 's/^(TOSS_(CLIENT|SECRET)_KEY=test_[cs]k_)/# 예전 키 \1/' "$BE/.env")" && [ -n "$NEW_ENV" ] && printf '%s\n' "$NEW_ENV" > "$BE/.env"
  unset NEW_ENV
  echo "예전 토스 테스트 키는 쓸 수 없어서 .env에 주석으로 남겼어요"
fi
if ! grep -qE '^TOSS_(CLIENT|SECRET)_KEY=.' "$BE/.env" 2>/dev/null; then
  [ -s "$BE/.env" ] && [ -n "$(tail -c 1 "$BE/.env")" ] && echo >> "$BE/.env"   # 마지막 줄에 줄바꿈이 없으면 이어 붙지 않게
  (umask 077; printf 'TOSS_CLIENT_KEY=%s\nTOSS_SECRET_KEY=%s\n' "test_gck_docs_Ovk5rk1EwkEbP0W43n07xlzm" "test_gsk_docs_OaPz8L5KdmQXkzRz3y47BMw6" >> "$BE/.env")
  echo "크레딧 충전용 토스 공개 테스트 키를 넣었어요"
fi
if grep -q '^TOSS_CLIENT_KEY=.' "$BE/.env" && grep -q '^TOSS_SECRET_KEY=.' "$BE/.env"; then
  TOSS_CLIENT_KEY="$(sed -n 's/^TOSS_CLIENT_KEY=//p' "$BE/.env" | tail -n 1 | tr -d '\r')"
  TOSS_SECRET_KEY="$(sed -n 's/^TOSS_SECRET_KEY=//p' "$BE/.env" | tail -n 1 | tr -d '\r')"
  export TOSS_CLIENT_KEY TOSS_SECRET_KEY
else echo "토스 키가 하나만 있어서 크레딧 충전은 안 돼요. .env의 TOSS_CLIENT_KEY와 TOSS_SECRET_KEY를 둘 다 채우거나 둘 다 지워 주세요"
fi

# 부위 나누기 기준 파일 (사진이라 git에 없음, 메신저로 받아 AI 폴더에 넣기). 없으면 얼굴 점으로 부위를 그림
REF="IMG_3096"
if [ -s "$REF.jpeg" ] && [ -s "$REF.png" ] && [ -s labelmap.txt ]; then
  # AI 코드가 읽는 CVAT 폴더 모양으로 맞춤 (reference_masks는 git에서 제외됨)
  mkdir -p reference_masks/SegmentationClass && cp labelmap.txt reference_masks/ && cp "$REF.png" reference_masks/SegmentationClass/ \
    && export ENGINE_REFERENCE="$REF.jpeg" ENGINE_ANNOTATIONS="reference_masks"
else echo "부위 기준 파일($REF.jpeg, $REF.png, labelmap.txt)이 없어서 얼굴 점으로 부위를 나눠요"
fi

# 6. 켜기
trap 'kill $(jobs -p) 2>/dev/null' EXIT
if used 8000; then echo "AI 서버: 이미 켜져 있어요"
else ENGINE_KEY=local-dev-key .venv/bin/python -m uvicorn engine_server:app --port 8000 & fi

if used 8080; then echo "Spring: 이미 켜져 있어요"
else
  cd "$BE" && mkdir -p target
  echo "Spring을 켜요 (처음에는 라이브러리를 받느라 몇 분 걸려요. 로그: target/spring.log)"
  ./mvnw -q spring-boot:run > "$LOG" 2>&1 &
fi

if used 5173; then echo "화면: 이미 켜져 있어요"
else
  cd "$WEB" || stop "frontend 폴더가 없어요."
  [ -d node_modules ] && cmp -s package-lock.json node_modules/.installed-lock 2>/dev/null || { npm install --no-fund --no-audit || stop "화면 설치에 실패했어요."; cp package-lock.json node_modules/.installed-lock 2>/dev/null; }
  npm run dev &
fi

echo "켜지는 중..."
wait_for "curl -fs http://localhost:8000/health >/dev/null" 90 && echo "AI 서버 켜짐 (8000)" || echo "AI 서버가 안 켜졌어요. 위 오류를 확인하세요"
wait_for "curl -fs http://localhost:8080/api/health >/dev/null" 300 && echo "Spring 켜짐 (8080)" || { echo "Spring이 안 켜졌어요. 로그 끝부분:"; tail -n 30 "$LOG"; }
used 5173 && echo "화면 켜짐 (5173)"
open http://localhost:5173 2>/dev/null
echo "이 창을 닫으면 AI 서버, Spring, 화면이 같이 꺼져요"
wait
