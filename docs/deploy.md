# 배포 가이드 (무료: Vercel + Render + Supabase)

```
사용자 ──HTTPS──▶ Vercel (웹 화면, ○○.vercel.app)
                   └─ /api/* 를 Render로 전달 (같은 주소처럼 보여서 로그인 쿠키가 막히지 않는다)
                                 ▼
                         Render 무료 (Spring Boot, Docker, 512MB)
                           ├─ Supabase PostgreSQL (Session pooler)
                           ├─ Supabase Storage (인증 사진, S3 호환)
                           ├─ Render Key Value (Redis)
                           └─ Brevo (메일, HTTPS API)
UptimeRobot ── 5분마다 /actuator/health ──▶ Render (잠들지 않게)
```

| 서비스 | 쓰는 곳 | 무료 플랜에서 알아 둘 점 |
|---|---|---|
| Vercel | 웹 화면, `/api` 전달 | — |
| Render | 백엔드 | 15분 동안 요청이 없으면 잠든다 → UptimeRobot이 깨워 둔다 |
| Render Key Value | 리프레시 토큰, 요청 수 제한, 랭킹 | 재시작하면 데이터가 사라질 수 있다 (다시 로그인하면 됨, 랭킹은 DB로 다시 채움) |
| Supabase | DB, 사진 | 1주일 동안 사용이 없으면 일시 정지 (대시보드에서 다시 켬) |
| Brevo | 비밀번호 찾기 메일 | 하루 300통 |
| UptimeRobot | 깨워 두기 + 장애 알림 | 5분 간격 |

> 지역은 모두 **싱가포르**로 맞춘다 (Render에 한국 지역이 없어서, 한국에서 가깝고 서비스끼리 같은 곳).

---

## 1. Supabase (DB + 사진 저장소)

1. https://supabase.com 가입 → **New project**
   - Region: **Southeast Asia (Singapore)**
   - Database Password: 만들고 따로 적어 둔다 (`DB_PASSWORD`)
2. 상단 **Connect** → **Session pooler** 탭의 주소를 JDBC 형식으로 바꿔 적어 둔다
   - 보이는 값: `postgresql://postgres.abcdefgh:[PASSWORD]@aws-0-ap-southeast-1.pooler.supabase.com:5432/postgres`
   - `DB_URL` = `jdbc:postgresql://aws-0-ap-southeast-1.pooler.supabase.com:5432/postgres?sslmode=require`
   - `DB_USERNAME` = `postgres.abcdefgh` (점 뒤까지 포함)
   - ⚠️ **Transaction pooler(6543)는 쓰지 않는다.** 정산 중복 방지 잠금(advisory lock)이 연결 단위로 동작하기 때문
3. **Storage** → **New bucket** → 이름 `habitcrew-photos`, **Public은 끈다** (서버가 발급한 서명 주소로만 보이게)
4. **Storage** → **S3 Connection**(Settings)
   - Endpoint → `STORAGE_ENDPOINT` (예: `https://abcdefgh.storage.supabase.co/storage/v1/s3`)
   - Region → `STORAGE_REGION` (예: `ap-southeast-1`)
   - **New access key** → `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` (비밀 키는 한 번만 보이니 바로 적어 둔다)

테이블은 만들지 않아도 된다. 서버가 처음 뜰 때 Flyway가 V1~V8을 적용한다.

## 2. Brevo (메일)

1. https://www.brevo.com 가입
2. **Senders, Domains & Dedicated IPs** → **Senders** → 보내는 주소(예: 본인 Gmail) 추가 → 받은 메일에서 인증
   - `MAIL_FROM` = `HabitCrew <인증한주소@gmail.com>`
3. **SMTP & API** → **API Keys** → **Generate a new API key** → `BREVO_API_KEY`

> 도메인 없이 Gmail 주소로 보내면 받는 쪽에서 스팸함으로 갈 수 있다. 나중에 도메인을 사면 Brevo에 도메인을 인증해 해결한다.

## 3. Render (백엔드 + Redis)

1. https://render.com 에 GitHub 계정으로 가입
2. **New** → **Blueprint** → `habitCrew` 저장소 선택 → 저장소의 `render.yaml`을 읽어 아래 두 개를 만든다
   - `habitcrew-api` (Docker, 무료)
   - `habitcrew-redis` (Key Value, 무료)
3. 입력하라고 나오는 값(`sync: false`)을 넣는다

   | 키 | 값 |
   |---|---|
   | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | 1-2 |
   | `STORAGE_ENDPOINT`, `STORAGE_REGION`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` | 1-4 |
   | `BREVO_API_KEY`, `MAIL_FROM` | 2 |
   | `VAPID_SUBJECT` | `mailto:본인주소@gmail.com` |
   | `WEB_BASE_URL`, `CORS_ALLOWED_ORIGINS` | 4단계의 Vercel 주소 (모르면 일단 `https://habitcrew.vercel.app`, 나중에 고친다) |

   `JWT_SECRET`은 Render가 무작위로 만들고, `REDIS_URL`은 Key Value에서 자동으로 연결된다.
4. 배포가 끝나면 서비스 주소(예: `https://habitcrew-api.onrender.com`)를 확인하고
   `https://○○.onrender.com/actuator/health` 가 `{"status":"UP"}` 인지 본다

> 처음 빌드는 5~10분 걸린다. 이후에는 `backend/`가 바뀐 커밋이 **GitHub CI를 통과하면** 자동으로 다시 배포된다.

## 4. Vercel (웹)

1. 3-4의 Render 주소가 `https://habitcrew-api.onrender.com`이 아니면 `apps/web/vercel.json`의 `destination`을 그 주소로 고치고 푸시한다
2. https://vercel.com 에 GitHub 계정으로 가입 → **Add New** → **Project** → `habitCrew` 저장소
   - **Root Directory**: `apps/web`
   - Framework: Vite (자동 인식), 나머지는 기본값
3. **Deploy** → 받은 주소(예: `https://habitcrew.vercel.app`)를 Render의 `WEB_BASE_URL`, `CORS_ALLOWED_ORIGINS`에 넣는다 (Render는 값을 바꾸면 다시 배포됨)

이후에는 main에 푸시할 때마다 자동으로 다시 배포된다.

## 5. UptimeRobot (잠들지 않게 + 장애 알림)

1. https://uptimerobot.com 가입 → **New monitor**
2. HTTP(s), URL: `https://○○.onrender.com/actuator/health`, 간격 **5분**
   - Render 주소로 직접 보낸다 (Vercel을 거치지 않게)
   - 서버가 내려가면 메일로 알려 준다

이렇게 하면 0시 5분 정산, 밤 10시 마감 알림, 매시 체험 계정 정리가 제시간에 돈다.
(혹시 잠들어 있었더라도 정산은 깨어날 때 지난 7일을 따라잡는다.)

## 6. 확인

- [ ] 웹 주소에서 "로그인 없이 둘러보기" → 체험 크루, 사진이 보인다
- [ ] 회원가입 → 크루 만들기 → 사진 인증
- [ ] 비밀번호 찾기 메일이 온다 (스팸함도 확인)
- [ ] 휴대폰에서 알림 켜기 → 다른 계정으로 댓글 → 푸시가 온다
- [ ] 휴대폰 홈 화면에 추가(앱 설치)

## 문제가 생기면

| 증상 | 확인할 것 |
|---|---|
| Render 배포가 실패 | Render → Logs. `Could not resolve placeholder 'X'` 면 환경 변수 X가 빠진 것 (일부러 기본값을 두지 않았다) |
| DB 연결 실패 | `DB_URL`이 Session pooler(5432) 주소인지, `DB_USERNAME`이 `postgres.프로젝트ID`인지 |
| 사진이 안 올라가거나 안 보임 | 버킷 이름, S3 키, Region. 그래도 안 되면 Cloudflare R2로 바꿔도 된다 (`STORAGE_*`만 변경) |
| 로그인이 자꾸 풀림 | 웹을 Vercel 주소로 열었는지 (Render 주소로 직접 열면 쿠키 경로가 달라진다) |
| 요청이 403 | `CORS_ALLOWED_ORIGINS`가 실제 Vercel 주소와 정확히 같은지 (끝에 `/` 없이) |
| 체험 계정이 바로 막힘(429) | 사용자 IP를 못 읽는 것. Render 로그로 `X-Forwarded-For` 단계를 확인해 `TRUSTED_PROXY_HOPS` 조정 |
