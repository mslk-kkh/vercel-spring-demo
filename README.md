# vercel-spring-demo

Vercel 배포를 검증하기 위한 최소 Spring Boot 앱입니다. 인덱스 페이지에서 Vercel Marketplace
Postgres의 `users` 테이블을 조회해 표로 보여줍니다.

## 왜 컨테이너인가

Vercel Functions의 공식 런타임은 Node.js / Bun / Python / Rust / Go / Ruby / Wasm / Edge 뿐이고
**Java 런타임은 없습니다.** 권장 커뮤니티 런타임(Bash, Deno, PHP)에도 JVM은 없습니다.
Vercel에서 Spring Boot를 돌리는 유일한 방법은
[Container Images](https://vercel.com/docs/functions/container-images) 입니다.
프로젝트 루트의 `Dockerfile.vercel`을 Vercel이 자동 감지해서 이미지를 빌드하고,
Vercel Container Registry에 푸시한 뒤 모든 트래픽을 그 컨테이너로 라우팅합니다.

## 배포 절차

1. **GitHub import** — Vercel 대시보드 → Add New → Project → 이 저장소 선택.
   Framework Preset은 `Other`로 둡니다. `Dockerfile.vercel`이 있으면 빌드 설정은 필요 없습니다.
2. **Postgres 연결** — 프로젝트의 Storage 탭 → Marketplace에서 Postgres 공급자(Neon 등) 생성 →
   현재 프로젝트에 연결. `DATABASE_URL`, `DATABASE_URL_UNPOOLED`, `PG*`, `POSTGRES_*` 환경변수가
   자동 주입됩니다.
3. **재배포** — 환경변수는 빌드/런타임 시작 시점에 주입되므로, DB 연결 후 한 번 재배포합니다.
4. 인덱스 페이지 접속 → `users` 테이블 3건이 보이면 성공.

## users 테이블

```
public.users(user_id int4, username varchar, email varchar, created_at timestamp)
```

`schema.sql`은 `create table if not exists`라 **이미 있는 테이블은 건드리지 않습니다.**
빈 DB로 처음 배포할 때만 위 스키마로 생성됩니다.
`data.sql`은 테이블이 완전히 비어 있을 때만 데모 3건을 넣습니다(`where not exists`).
기존 데이터가 있으면 아무것도 하지 않습니다.

`created_at`은 timezone 없는 `timestamp`이므로 Java 쪽에서 `LocalDateTime`으로 매핑합니다.

## 엔드포인트

| 경로           | 설명                                        |
| -------------- | ------------------------------------------- |
| `/`            | `users` 테이블 HTML 표 (Thymeleaf)          |
| `/api/users`   | 같은 데이터를 JSON으로                      |
| `/api/health`  | 기동 여부 + DB 연결 여부                    |

## 인증 방식 두 가지

Marketplace 공급자에 따라 주입되는 환경변수 모양이 다릅니다. 앱이 자동으로 판별합니다.

### 1. 비밀번호 방식 (Neon, Supabase 등)

| 이름           | 설명                                                                  |
| -------------- | --------------------------------------------------------------------- |
| `DATABASE_URL` | `postgres://user:pass@host/db`. 없으면 `POSTGRES_URL` → `DATABASE_URL_UNPOOLED` → `POSTGRES_URL_NON_POOLING` 순으로 탐색 |

JDBC는 이 형태를 직접 못 읽습니다. `config/PostgresUrl`이 `jdbc:postgresql://...` + 별도
자격증명으로 변환하고, PgBouncer 호환을 위해 `prepareThreshold=0`을 덧붙입니다.

### 2. RDS IAM 방식 (AWS Aurora/RDS)

**비밀번호가 존재하지 않습니다.** `PGHOST` + `AWS_ROLE_ARN`이 있으면 이 모드가 선택됩니다.

| 이름                | 설명                                                    |
| ------------------- | ------------------------------------------------------- |
| `PGHOST` `PGPORT` `PGDATABASE` `PGUSER` `PGSSLMODE` | 접속 대상                       |
| `AWS_ROLE_ARN`      | 앱이 assume 할 IAM 역할                                 |
| `AWS_RESOURCE_ARN`  | 리전 판정에 사용 (아래 참고)                            |

연결 절차: Vercel OIDC 토큰 → `sts:AssumeRoleWithWebIdentity`로 임시 AWS 자격증명 →
그 자격증명으로 RDS IAM 인증 토큰(15분짜리) 서명 → 그 토큰을 비밀번호로 Postgres 접속.

구현상 주의점 세 가지:

- **OIDC 토큰은 환경변수가 아닙니다.** 빌드/로컬에선 `VERCEL_OIDC_TOKEN`이지만, 실행 중인
  Vercel Function에는 **`x-vercel-oidc-token` 요청 헤더**로 들어옵니다. 커넥션 풀은 요청
  컨텍스트 밖 백그라운드 스레드에서 커넥션을 열기 때문에, `VercelOidcTokenSource`가 필터로
  마지막 토큰을 캐시합니다(토큰 TTL 2시간, 재사용 90분이라 여유가 충분).
- **`AWS_REGION`을 믿으면 안 됩니다.** Vercel이 이 값을 **함수 실행 리전으로 덮어씁니다.**
  멀티리전/페일오버 시 DB가 없는 리전을 가리킬 수 있습니다. 그래서 `AwsRegions`가
  `AWS_RESOURCE_ARN`에 박힌 리전(`arn:aws:rds:**ap-northeast-2**:...`)을 우선합니다.
- **토큰은 커넥션마다 새로 발급됩니다.** Hikari는 비밀번호 회전을 모르므로,
  `IamAuthDataSource`가 물리 커넥션을 열 때마다 토큰을 만들고 `maxLifetime`을 10분으로 잡아
  15분 만료 전에 커넥션을 교체합니다.

### 공통

| 이름           | 설명                                        |
| -------------- | ------------------------------------------- |
| `PORT`         | 미설정 시 80. Vercel도 기본 80으로 트래픽을 보냄 |
| `DB_POOL_SIZE` | 인스턴스당 Hikari 최대 커넥션 수 (기본 5)   |

## AWS IAM 방식 배포 체크리스트

1. 프로젝트 Settings → Security → **Secure backend access with OIDC federation** 활성화.
2. IAM 신뢰 정책의 `aud`가 토큰의 실제 `aud`와 일치해야 합니다. 이 앱은 Vercel이 준 토큰을
   **그대로** STS에 넘깁니다(기본 `aud`는 `https://vercel.com/[TEAM_SLUG]`). Marketplace가
   만든 역할이 `sts.amazonaws.com`을 기대한다면, IAM Identity Provider의 Audiences에
   `https://vercel.com/[TEAM_SLUG]`를 추가하고 신뢰 정책 조건도 맞춰야 합니다.
3. DB가 `ap-northeast-2`에 있으므로 함수 리전을 **`icn1`(서울)**로 맞추세요.
   기본값 `iad1`이면 쿼리마다 태평양을 왕복합니다.
4. `PGUSER`에 `rds_iam` 역할이 부여되어 있어야 IAM 인증이 동작합니다.

문제가 생기면 `/api/health`의 `oidcTokenAvailable`과 인덱스 페이지의 예외 체인을 먼저 보세요.
STS 거부는 `InvalidIdentityTokenException` / `AccessDenied`로, DB 도달 불가는 커넥션 타임아웃으로
구분됩니다.

## 로컬 실행

```bash
docker run -d --name vsd-pg -e POSTGRES_PASSWORD=pass -e POSTGRES_USER=appuser \
  -e POSTGRES_DB=appdb -p 55432:5432 postgres:17-alpine

./gradlew bootJar
PORT=8080 DATABASE_URL='postgres://appuser:pass@localhost:55432/appdb?sslmode=disable' \
  java -jar build/libs/vercel-spring-demo-0.0.1-SNAPSHOT.jar
```

AWS IAM 방식을 로컬에서 시험하려면 OIDC 토큰을 먼저 받아옵니다:

```bash
vercel link && vercel env pull   # .env.local 에 VERCEL_OIDC_TOKEN 이 채워짐
```

컨테이너 이미지를 그대로 확인하려면:

```bash
docker build -f Dockerfile.vercel -t vsd .
docker run --rm -p 8081:80 -e DATABASE_URL='...' vsd
```
