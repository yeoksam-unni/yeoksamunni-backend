# 배포 (오라클 클라우드 무료 서버 + Docker)

서버 한 대에 4개를 띄웁니다.

| 컨테이너 | 하는 일 | 밖에서 접속 |
| --- | --- | --- |
| caddy | https 인증서 자동 발급, 요청을 app으로 넘김 | 80, 443 |
| app | Spring + 화면(Vue 빌드 결과를 static으로 포함) | X |
| ai | 주미님 AI 서버 (yeoksamunni-AI 레포 그대로) | X |
| mysql | DB (데이터는 볼륨에 보관) | X |

화면과 API가 같은 주소라서 세션 쿠키, CORS 설정을 따로 만질 필요가 없습니다.

## 1. 서버 준비 (처음 한 번)
오라클 콘솔에서 Ubuntu(ARM, Ampere A1) 서버를 만들고 공인 IP를 확인합니다.

**포트 열기는 두 군데**
- 콘솔: Networking → VCN → Security Lists → Ingress Rules에 TCP 80, 443 추가 (Source 0.0.0.0/0)
- 서버 안 (오라클 우분투는 자체 방화벽이 막고 있음)
  ```bash
  sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
  sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
  sudo netfilter-persistent save
  ```

**Docker 설치**
```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER   # 다시 접속하면 sudo 없이 docker 사용
```

## 2. 코드 받기
두 레포를 **같은 폴더에 나란히** 받습니다. 백엔드 레포가 비공개면 읽기 전용 토큰으로 받으세요.
```bash
mkdir -p ~/yeoksam && cd ~/yeoksam
git clone https://github.com/yeoksam-unni/yeoksamunni-backend.git
git clone https://github.com/yeoksam-unni/yeoksamunni-AI.git
```

## 3. 설정 (.env)
```bash
cd ~/yeoksam/yeoksamunni-backend/deploy
cp .env.example .env
openssl rand -hex 24   # 비밀번호·키로 쓸 값 만들기 (항목마다 새로)
nano .env
chmod 600 .env
```
- `DOMAIN`: 도메인이 없으면 공인 IP의 점을 `-`로 바꿔서 `158-101-1-2.sslip.io`처럼 씁니다. 따로 등록할 필요 없이 그 IP로 연결되고, https 인증서도 받을 수 있습니다.
- `MAIL_USERNAME`, `MAIL_PASSWORD`: 인증번호를 보낼 Gmail 주소와 앱 비밀번호. 비우면 회원가입, 비밀번호 찾기, 이메일로 리포트 받기를 할 수 없습니다.
- `MAIL2_USERNAME`, `MAIL2_PASSWORD`: 예비 Gmail (선택). 기본 계정이 막혔을 때만 씁니다.
- `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY`: 크레딧 충전용 토스 "주문서형, 결제창형 연동" **테스트** 키(`test_gck_`, `test_gsk_`). `.env.example`에는 토스 개발 문서에 공개된 테스트 키가 들어 있습니다. 라이브 키는 넣지 마세요. 다른 키면 서버가 켜지지 않고, 둘 다 비우면 충전만 안 됩니다.
- `.env`는 서버에만 둡니다. 채팅, 노션, git에 올리지 마세요.

## 4. 켜기
```bash
docker compose up -d --build     # 처음에는 이미지를 만드느라 10~20분
docker compose ps                # 4개 모두 running / healthy 인지
docker compose logs -f app       # Spring 로그 (Ctrl+C로 빠져나옴)
```
브라우저에서 `https://DOMAIN` 으로 접속합니다.

## 업데이트
```bash
cd ~/yeoksam/yeoksamunni-backend && git pull
cd ~/yeoksam/yeoksamunni-AI && git pull
cd ~/yeoksam/yeoksamunni-backend/deploy && docker compose up -d --build
```

## 자주 쓰는 명령
| 하고 싶은 것 | 명령 (deploy 폴더에서) |
| --- | --- |
| 상태 보기 | `docker compose ps` |
| 로그 보기 | `docker compose logs -f app` (`ai`, `mysql`, `caddy`) |
| 다시 시작 | `docker compose restart app` |
| 끄기 (데이터 유지) | `docker compose down` |
| DB 백업 | `docker compose exec mysql sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" yeoksam' > backup.sql` |
| GMS 연결 확인 | `docker compose exec ai python -c "import urllib.request as u; print(u.urlopen('https://gms.ssafy.io', timeout=5).status)"` |

`docker compose down -v` 는 **DB 데이터까지 지웁니다.** 쓰지 마세요.

## 막힐 때
- **https 접속이 안 됨**: 80, 443이 콘솔과 iptables 양쪽에서 열렸는지, `docker compose logs caddy`에 인증서 오류가 있는지 확인
- **ai가 healthy가 안 됨**: `docker compose logs ai`. ARM용 mediapipe 설치 오류면 공유해 주세요
- **리포트 문구가 기본 문장으로만 나옴**: `.env`의 `GMS_KEY`, 서버에서 GMS로 나가는 연결(위 확인 명령)
- **인증 메일이 안 옴**: `docker compose logs app | grep "메일 발송 실패"`. `MailAuthenticationException`이면 앱 비밀번호, `MailSendException`이면 서버에서 smtp.gmail.com:587로 나가는 연결 확인
- **`Pool overlaps with other one on this address space`**: 다른 Docker 네트워크와 주소가 겹친 것. `docker-compose.yml`의 `172.30.57`을 다른 값으로 바꾸기 (subnet, ip_range, caddy의 ipv4_address, app의 INTERNALPROXIES 모두 같이)
- **메모리가 부족함**: `docker stats`로 확인. 서버가 6GB 이하면 스왑을 2GB 추가
