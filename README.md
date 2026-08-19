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

`schema.sql`과 `data.sql`이 매 부팅마다 실행되며 둘 다 멱등(`if not exists`,
`on conflict do nothing`)이라 별도 마이그레이션 없이 첫 배포에서 테이블이 생성됩니다.

## 엔드포인트

| 경로           | 설명                                        |
| -------------- | ------------------------------------------- |
| `/`            | `users` 테이블 HTML 표 (Thymeleaf)          |
| `/api/users`   | 같은 데이터를 JSON으로                      |
| `/api/health`  | 기동 여부 + DB 연결 여부                    |

## 환경변수

| 이름           | 필수 | 설명                                                                    |
| -------------- | ---- | ----------------------------------------------------------------------- |
| `DATABASE_URL` | ✓    | Marketplace 연동 시 자동 주입. 없으면 인덱스 페이지가 안내 문구를 표시   |
| `PORT`         |      | 미설정 시 80. Vercel도 기본 80으로 트래픽을 보냄                        |
| `DB_POOL_SIZE` |      | 인스턴스당 Hikari 최대 커넥션 수 (기본 5)                               |

`DATABASE_URL`은 `postgres://user:pass@host/db` 형태라 JDBC가 직접 못 읽습니다.
`config/PostgresUrl`이 이를 `jdbc:postgresql://...` + 별도 자격증명으로 변환하고,
PgBouncer 호환을 위해 `prepareThreshold=0`을 덧붙입니다.
`DATABASE_URL`이 없으면 `POSTGRES_URL` → `DATABASE_URL_UNPOOLED` → `POSTGRES_URL_NON_POOLING`
순으로 탐색하므로 Neon 외 공급자에서도 동작합니다.

## 로컬 실행

```bash
docker run -d --name vsd-pg -e POSTGRES_PASSWORD=pass -e POSTGRES_USER=appuser \
  -e POSTGRES_DB=appdb -p 55432:5432 postgres:17-alpine

./gradlew bootJar
PORT=8080 DATABASE_URL='postgres://appuser:pass@localhost:55432/appdb?sslmode=disable' \
  java -jar build/libs/vercel-spring-demo-0.0.1-SNAPSHOT.jar
```

컨테이너 이미지를 그대로 확인하려면:

```bash
docker build -f Dockerfile.vercel -t vsd .
docker run --rm -p 8081:80 -e DATABASE_URL='...' vsd
```
