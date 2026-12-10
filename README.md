# 캘린더 톡

방마다 따로 쓰는 공유 달력. 카톡 채팅방처럼 '여자친구랑', '가족', '친구들' 방을 만들고, 방마다 그 사람들과 달력을 같이 쓴다.
웹을 먼저 만들고, 나중에 앱(Capacitor)으로 감쌀 예정.

- 운영 주소: **https://64-176-229-225.sslip.io**
- 서버·배포·카카오 설정·남은 할 일: [docs/운영.md](docs/운영.md)
- 날짜별 작업 기록: [docs/작업기록/](docs/작업기록/)

- **로그인**: 카카오 로그인 또는 이메일 회원가입. 로그인한 이름이 곧 '나' (기기별 설정 없음)
- **방 목록** (`/`): 내 방들. 방마다 멤버 사진과 다가오는 일정 한 줄
- **방 안** (`/rooms/:id`): 월 달력. 일정 색 = 누구 일정인지 (멤버마다 색, 보라 = 같이)
- **초대**: 방의 **초대** 버튼 → `/invite/<코드>` 링크 복사 → 카톡으로 보내기 → 받은 사람이 로그인하면 방에 들어온다
- **카톡 알림**: 방에서 일정이 바뀌면 다른 멤버의 카톡 "나와의 채팅"으로 알림. 알림 링크로 열면 그 날짜가 깜박인다
- 다른 사람이 고친 내용은 30초마다, 그리고 앱으로 돌아올 때 자동으로 새로 불러온다

## 구조

```
couple-calendar/
├─ client/   React + Vite + TypeScript (dev 5174)
├─ server/   Spring Boot 4 + JPA + PostgreSQL (8081)
├─ deploy/   nginx.conf.template, Dockerfile.web, Caddyfile, 데이터 옮기기 SQL
├─ docs/     운영 문서, 작업 기록
└─ docker-compose.prod.yml   운영: db + app + web(8081) + https(Caddy, 443)
```

DB 테이블: `users`, `user_kakao_tokens`, `rooms`, `room_members`, `room_events`.
(예전 두 사람용 테이블 `calendars`, `events`, `kakao_tokens` 와 임시 `legacy_pending_owner` 는 정리 전까지 남아 있다 — [운영 문서](docs/운영.md) 남은 할 일.)

## API

로그인이 필요한 API 는 `Authorization: Bearer <토큰>` 헤더를 보낸다 (토큰 30일).

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/auth/signup` | 이메일 가입 `{email, password, nickname}` → `{token, user}` |
| POST | `/api/auth/login` | 이메일 로그인 `{email, password}` → `{token, user}` |
| GET | `/api/auth/kakao/start?next=/경로` | 카카오 로그인 시작 (페이지 이동) |
| GET | `/api/auth/kakao/callback` | 카카오가 돌려보내는 곳 → `/auth/kakao#token=…` 화면으로 |
| GET / PATCH | `/api/me` | 내 정보 / 이름 바꾸기 `{nickname}` |
| GET / POST | `/api/rooms` | 내 방 목록 / 방 만들기 `{name}` |
| GET / PATCH | `/api/rooms/{id}` | 방 정보(멤버, 초대 코드) / 이름 바꾸기 |
| POST | `/api/rooms/{id}/invite` | 초대 링크 새로 만들기 |
| DELETE | `/api/rooms/{id}/members/me` | 방 나가기 (마지막 사람이면 방과 일정 삭제) |
| GET / PUT | `/api/rooms/{id}/members/me/notify` | 이 방 카톡 알림 켜짐 여부 / 켜기·끄기 `{enabled}` |
| GET | `/api/me/kakao` | 카톡 알림 가능 여부 `{available, linked, messageAllowed}` |
| POST | `/api/me/kakao/link` | 카카오 연결·메시지 동의 시작 `{next}` → `{url}` |
| GET | `/api/invites/{code}` | 초대 미리보기 (로그인 없이) |
| POST | `/api/invites/{code}/join` | 초대로 방 들어가기 |
| GET | `/api/rooms/{id}/events?from=YYYY-MM-DD&to=YYYY-MM-DD` | 기간과 겹치는 일정 |
| POST / PUT / DELETE | `/api/rooms/{id}/events[/{eventId}]` | 일정 추가 / 수정 / 삭제 |

일정 본문: `{title, startDate, endDate, startTime|null, endTime|null, location, memo, ownerUserId|null}`
(startTime 이 null 이면 하루 종일, ownerUserId 가 null 이면 "같이")

## 로컬 실행 (Windows)

Docker Desktop 을 켠 뒤:

```powershell
cd C:\workspace\couple-calendar\server
docker compose up -d          # Postgres (5433 포트, telpo 의 5432 와 안 겹침)
.\gradlew.bat bootRun         # API 서버 :8081
```

다른 터미널에서:

```powershell
cd C:\workspace\couple-calendar\client
npm install
npm run dev                   # http://127.0.0.1:5174
```

## 카카오 로그인

서버 설정: `KAKAO_REST_API_KEY`, `KAKAO_CLIENT_SECRET`(선택), `APP_BASE_URL` (로컬은 `server/.env`, 운영은 루트 `.env`).
키가 비어 있으면 카카오 로그인 버튼을 눌러도 "아직 준비되지 않았어요" 로 돌아온다 (이메일 가입은 된다).

카카오 디벨로퍼스 (앱 "calendar talk"):
1. 리다이렉트 URI: `http://127.0.0.1:5174/api/auth/kakao/callback`, `<운영 주소>/api/auth/kakao/callback`
2. 웹 도메인: 운영 주소 (카톡 알림 버튼 링크용. 로컬 주소는 등록이 안 된다)
3. 동의항목: 닉네임(필수), 프로필 사진(선택), 카카오톡 메시지 전송(선택, 카톡 알림용)

카톡 알림은 받는 사람 본인의 카카오 토큰(`user_kakao_tokens`)으로 "나와의 채팅"에 보낸다. 실제 등록 값은 [운영 문서](docs/운영.md).

## 배포 (telpo 와 같은 Vultr 서버)

telpo 는 80 포트, 이 앱은 **443(HTTPS, Caddy)** 과 **8081(예전 http, https 로 넘김)** 으로 같은 서버에 따로 올린다. 컨테이너·DB·볼륨이 모두 분리돼 있어서 서로 영향이 없다.

### 1) GitHub 에 올리기 (내 PC)

GitHub 에서 `couple-calendar` 레포를 **Private** 으로 만든 뒤:

```powershell
cd C:\workspace\couple-calendar
git init -b main
git add .
git commit -m "캘린더 톡 첫 버전"
git remote add origin https://github.com/<내 계정>/couple-calendar.git
git push -u origin main
```

### 2) 서버에서 처음 세팅

```bash
ssh root@<서버 IP>
cd /opt && git clone https://github.com/<내 계정>/couple-calendar.git
cd /opt/couple-calendar
cp .env.example .env && nano .env      # DB_PASSWORD, JWT_SECRET 을 긴 임의 문자열로
                                        # HTTPS: PUBLIC_DOMAIN, PUBLIC_URL, APP_BASE_URL 을 https 주소로
ufw allow 8081/tcp && ufw allow 443/tcp
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps   # db / app / web / https 가 Up 인지 확인
```

접속: `https://<도메인>` → 로그인 → 방 만들기 → **초대** 링크를 상대에게 전달.

### 3) 코드 수정 후 다시 배포

```bash
cd /opt/couple-calendar && git pull
docker compose -f docker-compose.prod.yml up -d --build
```

### 메모리

서버 RAM 이 2GB 라 Spring Boot 힙을 256MB 로 제한해 뒀다 (`server/Dockerfile`).
`free -h`, `docker stats --no-stream` 으로 가끔 확인할 것.

## 나중에 시중에 낼 때 할 일

- 진짜 도메인 구입 (지금은 무료 임시 도메인 sslip.io)
- DB 백업 (`pg_dump` 크론)
- 반복 일정, 공휴일 표시

자세한 남은 할 일은 [운영 문서](docs/운영.md).
