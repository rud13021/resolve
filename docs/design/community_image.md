# 커뮤니티 글 · 댓글 이미지 첨부 — 설계 (1부)

> 상태: **승인됨 (2026-12-15)** — "사용자가 정해야 할 것" 전체를 **권장안대로** 확정했어요. (4-1 TwelveMonkeys `imageio-webp` 추가 포함)
> 2부(구현)는 이 문서의 2 ~ 8단계 순서대로 `feat/community-image` 에서 진행해요.
> 각 단계 끝의 **「사용자가 정해야 할 것」** 은 결정 기록으로 남겨 두었어요. 문서 맨 끝에 전체 목록이 있어요.

## 0. 기준 코드와 전제

| 항목 | 내용 |
|---|---|
| 기준 커밋 | `origin/main` **a67146e** (`Merge branch 'feat/math-toolbar' into 'main'`) |
| 브랜치 · 작업 폴더 | `feat/community-image` (upstream 없음) · `../resolve-community-image` |
| 좋아요 · 수식 툴바 의존 | 지시서가 전제한 `008_board_like.sql`, `MathToolbar.vue`, `useMathInsert.js` 는 **이미 main 에 병합됨** (feat/board-like → feat/math-toolbar → main, a67146e). 따라서 별도 브랜치 위에서 할 필요 없이 **main 기준으로 설계**했어요. |
| 마이그레이션 번호 | main 의 `docs/migrations/` 마지막이 `008_board_like.sql` → 새 파일은 **009** |
| 화면 코드 기준 | `MathContent.vue`(KATEX_MACROS 를 `constants/katex.js` 에서 가져오는 판), `BoardFormView.vue`(좌우 분할 미리보기 판, c55d6c1), `CommentSection.vue`(compact 수식 툴바 · 미니 미리보기 판) — 모두 main 의 현재 파일 |
| 2부 진행 위치(권장) | 지금 만든 `feat/community-image` 그대로. 2부 시작 직전에 `git fetch` 후 main 이 더 나아갔으면 rebase 여부만 확인 |

### 읽으면서 확인한 기존 사실 (설계에 영향)

1. **글 삭제는 실제 삭제**예요. `BoardMapper.delete` = `DELETE FROM board`, 댓글은 `fk_comment_board ON DELETE CASCADE` 로 함께 지워져요. 관리자 삭제(`AdminBoardMapper.deleteBoard / deleteComment`)도 실제 삭제예요.
2. **회원 탈퇴는 소프트 삭제**(`status = 'INACTIVE'`)라 탈퇴 회원의 글은 남아요. 정지 회원(`SUSPENDED`)은 `JwtAuthenticationFilter` 에서 로그인이 필요한 모든 요청이 403 이 되고, 서비스에서는 `memberService.getActiveMember()` 로 막아요.
3. **숨김**: 숨긴 글은 상세 · 수정 · 댓글 API 에서 404(`getVisibleBoardOrThrow`). 숨긴 댓글은 목록에 자리는 남고 내용이 안내 문구로 바뀌어 내려가요(`CommentMapper` CASE). 숨긴 댓글은 수정할 수 없어요(`HIDDEN_COMMENT_LOCKED`).
4. **AiService 이미지 검증은 Content-Type 만 봐요.** 지시서에는 "파일 시그니처 검사"가 있다고 되어 있지만 실제 코드에는 `ALLOWED_IMAGE_TYPES.contains(contentType)` 와 크기 검사만 있어요. 이번 기능은 시그니처 + 실제 디코딩으로 새로 검증해요(4단계).
5. **`MathContent` text 모드는 게시판 밖에서도 널리 쓰여요.** (개념 이름, 문제 미리보기, 오답 노트 등 30곳 이상) → 이미지 표기 해석은 **켜는 prop 을 둔 곳(글 · 댓글)에서만** 동작해야 해요.
6. 프론트 `http.js` 기본 timeout 이 **10초**예요. 업로드는 따로 늘려야 해요.
7. 프로덕션에서 API 주소는 `VITE_API_BASE_URL` 로 다른 도메인일 수 있어요 → 본문에는 **상대 경로**만 저장하고 화면에서 baseURL 을 붙여요.
8. 백엔드에 `@EnableScheduling` · `@Scheduled` 가 하나도 없어요 → 정리 작업에 스케줄링 설정을 새로 켜야 해요.
9. 목록 API(`BoardSummaryResponse`)는 본문을 내려 주지 않아요 → 목록 화면은 바뀔 것이 없어요. 단, 키워드 검색은 본문 LIKE 라 이미지 표기 문자열(`/api/community/images/...`)에도 걸릴 수 있어요(영향 작음, 9단계 참고).

---

## 1단계. 정책

| 항목 | 결정 | 이유 · 대안 |
|---|---|---|
| 허용 형식 | **JPG · PNG · WEBP** | 풀이 사진(JPG), 캡처(PNG), 최근 브라우저 · 안드로이드 기본 형식(WEBP). 기존 `INVALID_IMAGE_FILE` 문구와도 같아요. |
| GIF | **허용 안 함** | 움직이는 GIF 는 재인코딩하면 첫 장면만 남고, 크기가 크며 학습 용도에 필요성이 낮아요. 정지 GIF 가 필요하면 PNG 로 바꿔 올리면 돼요. |
| SVG | **허용 안 함** | SVG 는 XML 이라 `<script>` · 이벤트 속성 · 외부 참조를 품을 수 있어 XSS 위험이 커요. 그래프 그림은 PNG 로 충분해요. |
| HEIC(아이폰) | **서버는 받지 않음, 브라우저가 JPG 로 바꿔서 보냄** | 아이폰 Safari 는 HEIC 를 그릴 수 있어서 7단계의 브라우저 축소(canvas → JPG) 과정에서 자연히 바뀌어요. 못 바꾼 경우엔 "JPG, PNG, WEBP …" 안내가 나가요. |
| 파일당 최대 크기(업로드 원본) | **10MB** | 지금 `spring.servlet.multipart.max-file-size` 와 `PAYLOAD_TOO_LARGE` 문구(10MB)가 이미 있어 그대로 써요. 브라우저가 먼저 줄여 보내므로 실제 전송은 보통 0.3 ~ 1MB 예요. |
| 저장되는 크기 | 긴 변 **최대 2048px** 로 서버가 다시 줄여 저장 | 4단계. 디스크 · 전송량을 일정하게 유지 |
| 가로 · 세로 한도(디코딩 전 검사) | **한 변 12,000px · 전체 4,000만 화소 이하** | 작은 파일로 거대한 이미지를 만들어 메모리를 터뜨리는 "압축 폭탄" 방지 |
| 글당 최대 개수 | **10장** | 풀이 과정 여러 장 + 문제 캡처를 넣기에 충분 |
| 댓글당 최대 개수 | **2장** | 댓글은 1,000자 · 짧은 답이라 "내 풀이 사진 한 장 + 보충 한 장" 정도 |
| 업로드 권한 | **로그인 회원만**, 정지 회원은 기존 글쓰기와 같이 차단 | 필터가 정지 회원 403, 서비스에서 `getActiveMember()` (탈퇴 · 없는 회원 401) |
| 회원당 업로드 횟수 제한 | **필요함: 24시간에 50장** | 업로드는 글 작성 없이도 디스크를 쓰므로 남용 방지가 필요해요. 새 인프라 없이 `community_image` 에서 최근 24시간 행 수를 세서 판단해요(삭제된 행은 세지 않으므로 "정리되기 전까지 기준"). 넘으면 429 `IMAGE_UPLOAD_LIMIT_EXCEEDED`. |
| 아직 글에 안 붙은(임시) 이미지 개수 | 상한 **30장** | 한 번에 쌓아 둘 수 있는 임시 파일 수 제한. 넘으면 같은 429 코드로 안내 |

설정값은 코드 상수 대신 `app.upload.*` 설정으로 빼서(2단계) 나중에 바꾸기 쉽게 해요.

### 사용자가 정해야 할 것 (1단계)
- **1-1.** 글당 10장 · 댓글당 2장 — 권장 그대로 / 댓글 0장(댓글은 이미지 금지) / 다른 숫자
- **1-2.** 회원당 24시간 50장 · 임시 30장 제한 — 권장 그대로 / 제한 없음 / 다른 숫자
- **1-3.** GIF · SVG 불허, HEIC 는 브라우저 변환만 — 권장 그대로

---

## 2단계. 저장소

### 구조
```
domain/board/image/                         (새 패키지, 게시판 도메인 아래)
├─ controller/CommunityImageController      업로드(POST) · 보기(GET)
├─ service/CommunityImageService            검증 · 재인코딩 · 기록 · 연결 · 정리
├─ service/ImageProcessor                   시그니처 판별 · 디코딩 · 축소 · 재인코딩 (순수 로직, 단위 테스트 쉽게)
├─ service/CommunityImageCleanupJob         @Scheduled 정리
├─ mapper/CommunityImageMapper (+ XML)
└─ dto/…                                    CommunityImage, CommunityImageResponse …
global/storage/
├─ StorageService (interface)               save(key, bytes) · open(key) · delete(key) · exists(key)
├─ LocalStorageService                      로컬 디스크 구현 (기본)
└─ UploadProperties (@ConfigurationProperties("app.upload"))
global/config/SchedulingConfig              @EnableScheduling
```
- `StorageService` 는 **키(상대 경로 문자열)** 만 주고받아요. S3 로 바꿀 때는 `S3StorageService` 를 추가하고 `app.upload.storage=s3` 같은 설정으로 고르면 돼요(지금은 만들지 않음).
- 서비스는 파일 경로를 직접 다루지 않아요 → 경로 조작 검사도 `LocalStorageService` 한 곳에만 있어요.

### 저장 경로 · 파일 이름
| 항목 | 결정 |
|---|---|
| 루트 | `app.upload.dir` (기본 `${UPLOAD_DIR:./uploads}` → 백엔드 실행 폴더 기준 `backend/uploads`) |
| 키 형식 | `community/{yyyy}/{MM}/{32자리 소문자 hex}.{jpg|png}` 예) `community/2026/12/3f2a…c1.jpg` |
| 이름 | `UUID.randomUUID()` 의 하이픈을 뺀 32자. **원본 파일 이름은 저장하지도 쓰지도 않아요.** |
| 경로 조작 방지 | 키는 서버가 만든 값만 쓰고, `LocalStorageService` 는 `root.resolve(key).normalize()` 가 `root` 안인지 다시 확인해요. 보기 API 는 정규식으로 이름을 먼저 걸러요. |
| 쓰기 | 같은 폴더에 임시 파일로 쓴 뒤 `Files.move(ATOMIC_MOVE)` → 반쯤 쓰인 파일이 보이지 않게 |
| git 제외 | 루트 `.gitignore` 에 `uploads/` 추가 (`backend/uploads/` 포함) |

### 보여 주는 URL 과 방식
| 방식 | 장점 | 단점 |
|---|---|---|
| 정적 리소스 매핑 (`addResourceHandlers("/uploads/**")`) | 빠르고 코드가 적음 | 숨김 글 · 삭제된 글 이미지를 막을 수 없음, 임시 · 연결 상태를 볼 수 없음 |
| **보기 컨트롤러 (선택)** | DB 상태를 보고 숨김 · 삭제 이미지를 404 로 막음, 응답 헤더를 직접 지정 | 요청마다 DB 조회 1번 (PK 같은 유니크 인덱스라 가벼움) |

- URL: **`GET /api/community/images/{fileName}`** — `fileName` = `{32hex}.{jpg|png}`. 본문에도 이 **상대 경로**를 그대로 써요.
  - `/api` 아래라 **개발 환경 vite 프록시(`/api → 8080`)를 그대로 타요.** 별도 프록시 설정이 필요 없어요.
  - 프로덕션에서 API 도메인이 다르면 화면이 `VITE_API_BASE_URL` 을 앞에 붙여요(6단계).
- **비로그인 조회 허용**: `<img>` 요청은 `Authorization` 헤더(JWT)를 싣지 못해서 로그인 여부로 거를 수 없어요. 게시글 자체가 비로그인 공개(`PUBLIC_GET_PATHS` 에 `/api/boards/*`)이니 이미지도 같아요. → `SecurityConfig.PUBLIC_GET_PATHS` 에 `/api/community/images/*` 추가.
- 응답 헤더
  - `Content-Type`: 기록된 형식 (`image/jpeg` · `image/png`)
  - `Cache-Control: public, max-age=3600` — 같은 URL 의 내용은 절대 바뀌지 않지만, **숨김 처리가 1시간 안에 반영**되도록 짧게 둬요.
  - `X-Content-Type-Options: nosniff`, `Content-Security-Policy: default-src 'none'`, `Content-Disposition: inline`
- 보이는 조건은 5단계 표 참고 (임시 · 연결됨은 보임, 숨김 글 · 숨김 댓글 · 지워진 글의 이미지는 404).

### 사용자가 정해야 할 것 (2단계)
- **2-1.** 저장 루트 기본값 `./uploads`(백엔드 실행 폴더 기준) — 권장 그대로 / 절대 경로(예: `~/resolve-uploads`)
- **2-2.** 캐시 `max-age=3600`(숨김이 최대 1시간 늦게 반영) — 권장 그대로 / 하루(86400, 빠르지만 숨김 반영이 늦음)
- **2-3.** 보기 API 비로그인 허용 — 권장 그대로 (게시글이 공개라 막을 방법이 사실상 없음)

---

## 3단계. DB

### 테이블 하나로 글 · 댓글 모두 처리
글용 · 댓글용 테이블을 나누면 업로드(아직 어디에도 안 붙음) 기록을 어디에 둘지 애매하고, 보기 API · 정리 작업이 두 번씩 필요해요. → **`community_image` 하나**에 `board_id` · `comment_id` 를 둘 다 두고, 둘 중 **최대 하나만** 채워요.

```sql
-- docs/migrations/009_community_image.sql (안)
USE resolve_db;

CREATE TABLE IF NOT EXISTS community_image (
    image_id       BIGINT       NOT NULL AUTO_INCREMENT,
    member_id      BIGINT       NOT NULL COMMENT '올린 회원 ID',
    file_name      CHAR(36)     NOT NULL COMMENT '보기 URL 의 파일 이름 (32hex.jpg|png)',
    storage_key    VARCHAR(120) NOT NULL COMMENT '저장소 키 (community/yyyy/MM/파일 이름)',
    content_type   VARCHAR(20)  NOT NULL COMMENT '저장된 형식 (image/jpeg, image/png)',
    byte_size      INT          NOT NULL COMMENT '저장된 파일 크기 (byte)',
    width          INT          NOT NULL COMMENT '저장된 가로 (px)',
    height         INT          NOT NULL COMMENT '저장된 세로 (px)',
    original_type  VARCHAR(20)  NOT NULL COMMENT '올라온 원본 형식 (JPEG, PNG, WEBP)',
    original_size  INT          NOT NULL COMMENT '올라온 원본 크기 (byte)',
    board_id       BIGINT       NULL     COMMENT '연결된 게시글 ID (댓글 이미지면 NULL)',
    comment_id     BIGINT       NULL     COMMENT '연결된 댓글 ID (글 이미지면 NULL)',
    status         VARCHAR(20)  NOT NULL DEFAULT 'TEMP' COMMENT 'TEMP: 업로드만 됨 · ATTACHED: 글/댓글에 연결됨',
    status_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '상태가 바뀐 시각 (정리 기준)',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (image_id),
    UNIQUE KEY uk_community_image_file (file_name),
    INDEX idx_community_image_board (board_id),
    INDEX idx_community_image_comment (comment_id),
    INDEX idx_community_image_member (member_id, created_at),
    INDEX idx_community_image_cleanup (status, status_at),
    CONSTRAINT fk_community_image_member FOREIGN KEY (member_id)
        REFERENCES member (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_community_image_board FOREIGN KEY (board_id)
        REFERENCES board (board_id) ON DELETE SET NULL,
    CONSTRAINT fk_community_image_comment FOREIGN KEY (comment_id)
        REFERENCES comment (comment_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='커뮤니티 글 · 댓글 이미지';
```

| 결정 | 이유 |
|---|---|
| 상태는 **TEMP / ATTACHED 두 가지** | 수정으로 빠진 이미지는 다시 TEMP(`status_at = NOW()`)로 돌려서 "업로드만 된 이미지"와 같은 규칙(24시간 뒤 정리)을 타요. 상태를 늘리지 않아도 돼요. |
| 글 · 댓글 FK 는 **ON DELETE SET NULL** (CASCADE 아님) | 행을 DB 가 바로 지워 버리면 **실제 파일 경로를 잃어** 파일이 영영 남아요. SET NULL 이면 "ATTACHED 인데 board_id · comment_id 가 모두 NULL" 인 행이 남고, 정리 작업이 파일과 함께 지워요. 사용자 삭제 · 관리자 삭제 · 글 삭제로 인한 댓글 CASCADE 까지 **서비스 코드를 고치지 않아도 모두** 잡혀요. |
| "둘 중 하나만" 은 **서비스에서 보장** (CHECK 제약 없음) | MySQL 은 FK 참조 동작(SET NULL)이 걸린 칼럼을 CHECK 제약에 쓸 수 없어요(오류 3823). |
| 댓글 이미지는 `comment_id` 만 채움 | 글이 지워지면 댓글이 CASCADE 로 지워지고, 그때 `comment_id` 가 SET NULL 되어 같은 방식으로 정리돼요. |
| 회원 FK 는 **CASCADE** | `board_like` 와 같은 규칙. 회원은 소프트 삭제라 실제로 행이 지워질 일은 거의 없어요. 만약 지워지면 파일만 남는데, 8단계의 "기록 없는 파일 점검"(선택)으로 잡아요. |
| `file_name` 유니크 | 보기 API 가 이 값으로 찾아요. |
| `idx_community_image_member (member_id, created_at)` | 24시간 업로드 수 세기 |
| `idx_community_image_cleanup (status, status_at)` | 정리 작업 조회 |

- `docs/schema.sql` 에는 `board_like` 아래에 같은 `CREATE TABLE community_image` 를 주석(`-- 커뮤니티 이미지 (docs/migrations/009_community_image.sql)`)과 함께 넣어요. `docs/dummy_data.sql` 에는 넣지 않아요(파일이 없으면 이미지가 깨지므로).
- 마이그레이션은 008 과 같은 머리말(실행 명령 · 여러 번 실행해도 안전) 형식으로 써요.

### 사용자가 정해야 할 것 (3단계)
- **3-1.** 테이블 하나(`community_image`) + 글 · 댓글 FK `ON DELETE SET NULL` — 권장 그대로 / CASCADE(파일 정리를 서비스 삭제 코드에서 따로 해야 함)
- **3-2.** 마이그레이션 번호 **009** — 다른 브랜치에서 009 를 쓰는 작업이 있다면 알려 주세요.

---

## 4단계. 업로드 API

### 엔드포인트
```
POST /api/community/images            (로그인 필요, multipart/form-data, 필드 이름: image)
→ 200 { success: true, data: { imageId, url, width, height }, message }

예) data = {
  "imageId": 31,
  "url": "/api/community/images/3f2a9c0e5b7d41a8a2c4e6f8091b3d5c.jpg",
  "width": 1600,
  "height": 1200
}
```
- 응답은 `ApiResponse`. `url` 은 본문에 넣을 **상대 경로** 그대로예요.
- `targetType`(글/댓글)은 받지 않아요. 같은 이미지가 글 · 댓글 어디에 붙을지는 5단계에서 저장할 때 정해져요.

### 처리 순서 (`CommunityImageService.upload`)
1. `memberService.getActiveMember(memberId)` (탈퇴 401, 정지는 필터에서 403)
2. **횟수 제한**: 최근 24시간 업로드 수 ≥ 50, 또는 TEMP 수 ≥ 30 → 429 `IMAGE_UPLOAD_LIMIT_EXCEEDED`
3. 비었거나 없음 → 400 `INVALID_IMAGE_FILE`. 10MB 초과는 Spring 이 먼저 `MaxUploadSizeExceededException` → 기존 `PAYLOAD_TOO_LARGE`(413). 서비스에서도 크기를 한 번 더 검사해요.
4. **형식 판별은 Content-Type 이 아니라 파일 앞부분(시그니처)으로**
   | 형식 | 시그니처 |
   |---|---|
   | JPEG | `FF D8 FF` |
   | PNG | `89 50 4E 47 0D 0A 1A 0A` |
   | WEBP | `52 49 46 46 ?? ?? ?? ?? 57 45 42 50` (`RIFF....WEBP`) |
   셋 다 아니면 400 `INVALID_IMAGE_FILE`. (Content-Type · 확장자는 보지 않아요)
5. **디코딩 전에 크기 확인**: `ImageIO.getImageReaders` 로 리더를 얻어 `reader.getWidth(0) / getHeight(0)` 만 읽고, 한 변 12,000px 초과 또는 4,000만 화소 초과면 400 `INVALID_IMAGE_FILE`. `ImageIO.setUseCache(false)` 로 임시 파일을 만들지 않아요.
6. **실제 디코딩**: `reader.read(0)` 가 실패하면(깨진 파일 · 시그니처만 흉내 낸 파일) 400 `INVALID_IMAGE_FILE`.
7. **방향 보정**: JPEG 의 EXIF Orientation(1 ~ 8)을 읽어 픽셀을 돌린 뒤 저장해요. (EXIF 를 지우면 방향 정보도 사라지므로 먼저 적용해야 사진이 눕지 않아요.)
8. **축소**: 긴 변이 2048px 보다 크면 비율을 지켜 2048px 로 줄여요 (`Graphics2D` + 고품질 보간, 크게 줄일 때는 절반씩 여러 번).
9. **재인코딩 = 메타데이터 제거**: 새 `BufferedImage` 를 다시 인코딩하므로 EXIF(GPS · 기기 정보), XMP, ICC 이외 텍스트 청크가 **모두 사라져요.**
   - 투명도가 없으면 → **JPEG 품질 0.85**
   - 투명도가 있으면(PNG 알파, WEBP 알파) → **PNG**
10. 파일 이름(UUID) · 키를 만들고 `StorageService.save` → 성공하면 `community_image` INSERT(TEMP). INSERT 가 실패하면 방금 저장한 파일을 지우고 예외를 그대로 던져요.

### 개인정보(EXIF GPS) 제거 — 방법 비교
| 방법 | 내용 | 장점 | 단점 |
|---|---|---|---|
| **A. 서버 재인코딩 (선택)** | 위 6 ~ 9. 디코딩한 픽셀만 다시 저장 | 메타데이터가 **구조적으로** 남을 수 없음, 축소 · 형식 통일을 함께 처리, 깨진 · 위장 파일도 걸러짐 | CPU 사용(2048px 이하라 장당 수십 ms 수준 예상), JPEG 재압축으로 화질 약간 손실 |
| B. 바이트 수준 청크 삭제 | JPEG APP1/APP13, PNG `eXIf`/`tEXt`/`iTXt`, WEBP `EXIF`/`XMP ` 청크만 잘라냄 | 화질 그대로, 빠름 | 형식마다 파서를 직접 짜야 하고 빠뜨리기 쉬움, 축소 불가, 실제 이미지인지 검증 못 함 |
| C. 브라우저(canvas) 재인코딩만 믿기 | 7단계에서 이미 함 | 서버 부담 없음 | **서버가 클라이언트를 믿으면 안 됨** (API 직접 호출로 원본 업로드 가능) |

→ **A 를 서버에서 반드시 하고, C 는 전송량을 줄이는 보조**로 둬요.

### 라이브러리
JDK 21 `ImageIO` 는 **JPEG · PNG 는 읽고 쓰지만 WEBP 는 읽지 못해요.** EXIF Orientation 읽기도 기본 제공이 없어요.

| 필요 | 후보 | 라이선스 | 크기(대략) | 대안 |
|---|---|---|---|---|
| WEBP 읽기 | **TwelveMonkeys `imageio-webp`** (`com.twelvemonkeys.imageio:imageio-webp`, 3.12.x) | BSD-3-Clause | 플러그인 + `imageio-core` · `common-lang/io/image` 합쳐 **1MB 안팎** (구현 때 정확히 확인) | ① WEBP 를 서버에서 받지 않고 브라우저가 항상 JPG/PNG 로 바꿔 보냄 (API 직접 호출로는 WEBP 불가) ② `webp-imageio`(네이티브 libwebp, 플랫폼별 .so/.dylib 필요 → 팀 개발 환경이 다양해 비추천) |
| EXIF Orientation 읽기 | **직접 구현 (~60줄)**: JPEG APP1 `Exif` 의 IFD0 에서 태그 `0x0112` 하나만 읽음 | — | 0 | `com.drewnoakes:metadata-extractor` (Apache-2.0, 약 0.7MB) — 태그 하나 읽자고 넣기엔 큼 |
| 축소 · 인코딩 | **JDK (`Graphics2D`, `ImageIO` JPEG/PNG writer)** | — | 0 | Thumbnailator(MIT) — 편하지만 필요 기능이 적어 불필요 |

- TwelveMonkeys 는 ImageIO SPI 플러그인이라 **의존성만 추가하면 `ImageIO` 가 WEBP 를 읽게** 돼요. 코드 변경이 거의 없어요.
- WEBP 로 **저장(쓰기)** 은 순수 자바 라이브러리가 마땅치 않아 하지 않아요 → 저장은 JPEG/PNG 로 통일.

### 오류 코드 (기존 형식: `ErrorCode` + `BusinessException`)
| 코드 | HTTP | 문구(안) | 비고 |
|---|---|---|---|
| `INVALID_IMAGE_FILE` (기존) | 400 | JPG, PNG, WEBP 형식의 이미지 파일만 업로드할 수 있습니다. | 형식 · 손상 · 크기(가로세로) 초과 |
| `PAYLOAD_TOO_LARGE` (기존) | 413 | 업로드 가능한 파일 크기(10MB)를 초과했습니다. | |
| `IMAGE_UPLOAD_LIMIT_EXCEEDED` (새) | 429 | 이미지를 너무 많이 올렸어요. 잠시 후 다시 시도해 주세요. | `codeExposed=true` (화면이 재시도 버튼 대신 안내만) |
| `IMAGE_NOT_FOUND` (새) | 404 | 이미지를 찾을 수 없어요. | 보기 API |
| `INVALID_IMAGE_REFERENCE` (새) | 400 | 사용할 수 없는 이미지가 들어 있어요. 이미지를 다시 올려 주세요. | 5단계, `field = "content"` |
| `TOO_MANY_IMAGES` (새) | 400 | 이미지는 게시글에 10장, 댓글에 2장까지 넣을 수 있어요. | 5단계, `field = "content"` |

### 사용자가 정해야 할 것 (4단계)
- **4-1.** **새 라이브러리 TwelveMonkeys `imageio-webp` 추가** (BSD-3, 약 1MB) — 권장: 추가 / 대안: 서버는 WEBP 를 받지 않음(브라우저가 항상 변환)
- **4-2.** 서버 재인코딩으로 EXIF 제거 + 긴 변 2048px 축소 + JPEG 품질 0.85 — 권장 그대로 / 축소 기준 다르게(예: 1600px)
- **4-3.** 새 오류 코드 4개(위 표) 이름 · 문구 — 권장 그대로

---

## 5단계. 본문과 연결

### 표기 형식 비교
| 방식 | 장점 | 단점 |
|---|---|---|
| **본문 안 표기 `![설명](/api/community/images/….jpg)` (선택)** | 글 중간 원하는 자리에 사진(풀이 1단계 사진 → 설명 → 2단계 사진), 댓글에도 같은 방식, 별도 첨부 API · 칸이 필요 없음, Markdown 과 같은 모양이라 익숙함, 수정 = 글자 지우기 | 본문에서 표기를 해석해야 함(서버 연결 · 화면 표시), 표기를 손으로 망가뜨릴 수 있음(그 경우 글자로만 보임) |
| 첨부 목록으로 따로 | 해석이 필요 없음, 순서만 관리 | 글과 사진의 위치 관계가 사라짐, 요청 DTO · 응답 · 화면에 `imageIds` 칸이 새로 필요, 댓글 UI 가 복잡해짐 |

→ **본문 안 표기**로 정해요. 수학 풀이는 "사진 + 그 아래 설명" 흐름이 중요해서예요.

### 표기 규칙 (서버 · 화면이 같은 정규식을 써요)
```
!\[([^\]\n]{0,100})\]\(/api/community/images/([0-9a-f]{32}\.(?:jpg|png))\)
```
- 설명(alt) 100자 이내, 줄바꿈 · `]` 불가. 주소는 **우리 서버 이미지 경로만** 매칭돼요.
- 매칭되지 않는 표기(외부 URL, `javascript:`, 오타)는 **서버가 검사하지 않고 화면에서도 글자 그대로** 보여요. → 외부 이미지 · XSS 경로가 생기지 않아요.

### 저장 · 수정 시 연결 (`CommunityImageService.syncImages(memberId, target, content)`)
`BoardService.createBoard / updateBoard`, `CommentService.createComment / updateComment` 의 **같은 트랜잭션 안**에서, 글 · 댓글 INSERT/UPDATE 직후 불러요.
1. 본문에서 위 정규식으로 파일 이름을 뽑아 **중복 제거** (같은 사진을 두 번 넣는 것은 허용, 개수는 1장으로 셈)
2. 개수 > 글 10 / 댓글 2 → 400 `TOO_MANY_IMAGES`
3. `SELECT … FROM community_image WHERE file_name IN (…) FOR UPDATE` 로 잠그고 하나씩 검사
   - 기록이 없음 → 400 `INVALID_IMAGE_REFERENCE`
   - `member_id` ≠ 작성자 → 400 `INVALID_IMAGE_REFERENCE` (**남이 올린 이미지 사용 거부**)
   - `ATTACHED` 인데 **다른** 글/댓글에 붙어 있음 → 400 `INVALID_IMAGE_REFERENCE` (한 이미지는 한 곳에만. 다른 글에 쓰려면 다시 올려요)
   - `ATTACHED` 이고 두 대상이 모두 NULL(지워진 글의 이미지) → 400 `INVALID_IMAGE_REFERENCE`
   - `TEMP` 이거나 이미 **이 대상**에 붙어 있음 → 통과
4. 통과한 것 중 TEMP → `ATTACHED`, 대상 ID 채움, `status_at = NOW()`
5. 이 대상에 붙어 있었는데 새 본문에 없는 것 → `TEMP`, 대상 ID NULL, `status_at = NOW()` (**수정으로 빠진 이미지는 24시간 뒤 정리**. 그 사이 되돌리기 · 다시 넣기 가능)
6. 거부되면 예외로 트랜잭션 전체가 롤백돼 글도 저장되지 않아요.

서버는 표기를 **고치지 않아요**(본문 그대로 저장). 검사만 해요.

### 삭제 · 숨김
| 상황 | 처리 |
|---|---|
| 글 삭제(작성자 · 관리자) | FK SET NULL → `ATTACHED` + 대상 없음 → 다음 정리 때 파일 · 행 삭제. 보기 API 는 그 즉시 404 |
| 글 삭제로 댓글 CASCADE | 댓글 이미지도 같은 방식 (`comment_id` SET NULL) |
| 댓글 삭제(작성자 · 관리자) | 같은 방식 |
| 관리자가 **글 숨김** | 보기 API 404 (그 글 이미지 + 그 글 댓글 이미지 모두). 숨김을 풀면 다시 보여요. 파일은 지우지 않아요. |
| 관리자가 **댓글 숨김** | 그 댓글 이미지 보기 API 404. 목록에는 이미 내용 대신 안내 문구가 내려가 표기 자체가 안 보여요. |
| 회원 탈퇴 | 글이 남으므로 이미지도 그대로 (기존 규칙과 같음) |
| 회원 정지 | 기존 글 · 이미지는 그대로 보이고, 새 업로드만 막혀요 |

### 보기 API 가 보여 주는 조건
| 상태 | 보임? |
|---|---|
| TEMP (업로드 직후 · 수정으로 빠진 뒤 24시간 이내) | 보임 — 글쓰기 미리보기에 필요. URL 이 128비트 무작위라 추측할 수 없어요 |
| ATTACHED + 공개 글 / 공개 글의 공개 댓글 | 보임 |
| ATTACHED + 숨김 글 · 숨김 댓글 · 숨김 글의 댓글 | 404 |
| ATTACHED + 대상 없음(지워짐) | 404 |
| 기록 없음 · 파일 없음 | 404 |

### 사용자가 정해야 할 것 (5단계)
- **5-1.** 본문 안 Markdown 이미지 표기 방식 — 권장 그대로 / 첨부 목록 방식
- **5-2.** 한 이미지는 한 글/댓글에만 (다른 곳에 쓰려면 다시 업로드) — 권장 그대로
- **5-3.** 숨긴 글 · 댓글의 이미지는 작성자 포함 모두에게 404 (숨김을 풀면 복구) — 권장 그대로

---

## 6단계. 화면 표시

### `MathContent.vue` 변경
- 새 prop **`images: Boolean` (기본 false)**. `BoardDetailView`(글 본문), `CommentSection`(댓글 본문 · 미리보기), `BoardFormView`(미리보기)에서만 `images` 를 켜요. 다른 30여 곳은 그대로예요.
- 처리 순서 (text 모드, `images` 켜짐)
  1. 지금처럼 **전체를 HTML 이스케이프** (`escapeHtml`)
  2. 이스케이프된 문자열에서 5단계 정규식으로 이미지 표기를 찾아 `<img>` 로 바꿈
     - 주소 부분은 `[0-9a-f]` · `.jpg/.png` 뿐이라 이스케이프 영향이 없고, 설명(alt)은 1에서 이미 이스케이프되어 속성에 그대로 넣어도 안전해요.
     - `src` = `apiBase + "/api/community/images/" + fileName` (`apiBase` 는 `http.js` 와 같은 규칙: 개발 `''`, 프로덕션 `VITE_API_BASE_URL`)
     - 만드는 태그는 정해진 모양 하나뿐: `<img class="mc-image" src="…" alt="…" loading="lazy" decoding="async">`
  3. 줄바꿈 → `<br>`
  4. `renderMathInElement` (KaTeX). auto-render 는 **글자 노드만** 처리하고 `<img>` 의 `alt` 속성은 건드리지 않아요 → `$` 가 설명에 있어도 수식으로 바뀌지 않아요.
- 수식 안에 이미지 표기가 끼면(`$a ![x](…) b$`) 수식이 글자 노드 둘로 갈라져 수식이 깨진 채 보여요. → 입력 화면이 수식 안에는 이미지를 넣지 않게 해요(7단계).
- (선택) 최종 HTML 을 `DOMPurify.sanitize(html, { ALLOWED_TAGS: ['br', 'img'], ALLOWED_ATTR: ['src','alt','class','loading','decoding'] })` 로 한 번 더 거르는 이중 방어.

### 보이는 모양
| 항목 | 결정 |
|---|---|
| 크기 | `display:block; max-width:100%; max-height:480px; object-fit:contain; margin:12px 0; border-radius:var(--radius); border:1px solid var(--color-border)` |
| 지연 로딩 | `loading="lazy"`, `decoding="async"` |
| 크게 보기 | 컨테이너에 클릭 이벤트 위임 → `img.mc-image` 를 누르면 `AppModal`(`<dialog>`)에 원본 크기로 표시, Esc · 바깥 클릭으로 닫기. 키보드 접근을 위해 이미지에 `tabindex="0"` · Enter 처리 |
| alt | 설명이 비면 `"첨부 이미지"` |
| 불러오기 실패 | `error` 이벤트는 버블링되지 않으므로 **캡처 단계**(`addEventListener('error', …, true)`)로 잡아 그 자리를 `"이미지를 불러오지 못했어요."` 상자로 바꿔요 (숨김 · 삭제된 이미지도 이렇게 보여요) |

### 사용자가 정해야 할 것 (6단계)
- **6-1.** 이미지 표시는 글 · 댓글(과 그 미리보기)에서만 켬 — 권장 그대로
- **6-2.** 최대 높이 480px + 누르면 크게 보기 — 권장 그대로 / 높이 제한 없음

---

## 7단계. 입력 화면

### 넣는 방법 3가지 (글쓰기 · 댓글 공통)
| 방법 | 구현 |
|---|---|
| **"이미지" 버튼** | 수식 툴바 옆에 새 컴포넌트 `ImageAttachButton` (`components/board/`). 숨긴 `<input type="file" accept="image/jpeg,image/png,image/webp" multiple>` · 모바일에는 "카메라로 찍기" 용 `<input accept="image/*" capture="environment">` 도 둬요 (`ProblemSolveView` 의 Vision 업로드와 같은 방식) |
| **붙여넣기(Ctrl+V)** | textarea `paste` 이벤트에서 `clipboardData.files` 중 이미지가 있으면 기본 동작을 막고 업로드. 글자만 붙여넣을 때는 그대로 |
| **끌어 놓기** | textarea `dragover`/`drop` 에서 파일이 있을 때만 처리, 끌고 있는 동안 테두리 강조 |

### 업로드 전 브라우저 축소 · 압축 (`utils/imageCompress.js`, 새 라이브러리 없음)
- `createImageBitmap(file, { imageOrientation: 'from-image' })` 로 읽어 **사진 방향을 반영**한 뒤 canvas 에 그려요. (canvas 로 다시 만든 파일에는 EXIF 가 남지 않아요)
- 긴 변 **2048px** 로 줄이고, PNG 는 PNG 로(투명 배경 · 캡처 글씨 선명), 그 밖은 **JPEG 품질 0.85** 로.
- 이미 2048px 이하 · 1MB 이하인 JPG/PNG 는 그대로 보내요.
- 읽지 못하는 형식(HEIC 를 못 그리는 브라우저 등)은 원본을 보내고, 서버의 `INVALID_IMAGE_FILE` 안내가 나가요.

### 업로드 상태 · 재시도 (`composables/useImageUpload.js`)
- 업로드마다 상태 항목 `{ id, name, progress, status: 'uploading'|'failed', error }` 를 textarea 아래에 작은 줄로 보여요: "사진 올리는 중… 45%", 실패하면 "올리지 못했어요 · [다시 시도] [빼기]".
- axios `onUploadProgress` 사용, timeout **60초**(기본 10초는 짧음).
- 429 · 413 · 400 은 서버 문구를 그대로 보여 주고 다시 시도 버튼은 숨겨요(다시 해도 같으므로). 네트워크 오류 · 5xx 만 다시 시도.
- 업로드 중에는 **등록 버튼을 막고** "사진을 올리는 중이에요" 안내.

### 표기 넣기 — `useMathInsert` 재사용
- 지금 `insert(template)` 는 `$…$` 로 감싸고 □ 를 선택하는 수식 전용 로직이라 그대로 쓸 수 없어요.
- 그 안의 **"커서 위치에 글자 넣기"** 부분(execCommand `insertText` → 안 되면 `setRangeText` + `input` 이벤트, `maxlength` 검사)을 `insertTextAt(element, text, start, end)` 로 **뽑아내서 두 곳이 함께** 써요. (수식 툴바 동작은 바뀌지 않음 — `check:math` 와 기존 동작 확인으로 검증)
- 넣는 위치: 업로드를 시작한 순간의 커서 위치를 기억했다가, 끝나면 그 위치(그 사이 앞쪽 글자가 바뀌었으면 현재 커서)에 넣어요.
  - 커서가 **수식 안**(`isInsideMath`)이면 그 줄 끝으로 옮겨서 넣어요.
  - 줄 중간이면 앞뒤에 줄바꿈을 붙여 **이미지가 한 줄을 차지**하게 해요: `\n![사진](/api/community/images/….jpg)\n`
  - 기본 설명은 `사진`. 사용자가 `[ ]` 안을 고칠 수 있어요.
- 글자 수 제한(글 20,000 · 댓글 1,000)을 넘으면 넣지 않고 "글자 수 제한을 넘어서 이미지를 넣을 수 없어요." (업로드된 이미지는 TEMP 로 남았다가 정리)

### 개수 안내 · 미리보기 · 모바일
- 버튼 옆에 **"사진 3/10"**(댓글 "1/2"). 본문 표기 수 + 업로드 중인 수로 세고, 가득 차면 버튼을 막고 붙여넣기 · 끌어 놓기도 안내만 해요.
- 미리보기: `BoardFormView` 오른쪽 미리보기 · 댓글 미니 미리보기의 `MathContent` 에 `images` 를 켜면 TEMP 이미지도 바로 보여요.
- 모바일: 버튼 40×40 이상, 카메라 · 앨범 두 버튼, 375px 에서 상태 줄이 가로로 넘치지 않게.

### 영향 파일 (프론트)
`api/communityImage.js`(새), `utils/imageCompress.js`(새), `composables/useImageUpload.js`(새), `components/board/ImageAttachButton.vue`(새), `composables/useMathInsert.js`(넣기 로직 분리), `components/common/MathContent.vue`(`images` prop · 크게 보기 · 실패 표시), `views/community/BoardFormView.vue`, `components/board/CommentSection.vue`, `views/community/BoardDetailView.vue`(`images` 켜기)

### 사용자가 정해야 할 것 (7단계)
- **7-1.** 브라우저 축소 기준 긴 변 2048px · JPEG 0.85 — 권장 그대로
- **7-2.** 이미지는 항상 한 줄을 차지하게 넣기(줄 중간이면 줄바꿈 추가) — 권장 그대로
- **7-3.** 댓글에도 버튼 · 붙여넣기 · 끌어 놓기 모두 — 권장 그대로 / 댓글은 버튼만

---

## 8단계. 정리 작업

- `global/config/SchedulingConfig` 에 `@EnableScheduling` (지금 프로젝트에 스케줄 작업이 없어 처음 켜요).
- `CommunityImageCleanupJob` — **매시 15분** (`app.upload.cleanup-cron: "0 15 * * * *"`), 한 번에 최대 200건.
- 지울 대상
  1. `status = 'TEMP' AND status_at < NOW() - INTERVAL 24 HOUR` (업로드만 하고 등록 안 함 · 수정으로 빠진 지 24시간)
  2. `status = 'ATTACHED' AND board_id IS NULL AND comment_id IS NULL` (글 · 댓글이 지워짐)
- **지우는 순서: 파일 먼저, 행 나중**
  | 결과 | 처리 |
  |---|---|
  | 파일 삭제 성공 · 이미 없음(`NoSuchFileException`) | 행 삭제 |
  | 파일 삭제 실패(권한 · 입출력 오류) | 행을 남기고 경고 로그 → 다음 실행 때 다시 시도 |
  | 파일 삭제 후 행 삭제 직전에 서버가 죽음 | 다음 실행 때 "파일 없음" → 행 삭제 |
  - 반대 순서(행 먼저)로 하면 행이 사라진 뒤 파일 삭제가 실패할 때 **경로를 잃어 파일이 영영 남아요.**
- 각 행은 짧은 트랜잭션으로 따로 처리하고, 지우기 직전에 조건을 다시 확인(`DELETE … WHERE image_id = ? AND <위 조건>`)해서 **그 사이 글에 붙은 이미지를 지우지 않게** 해요.
- (선택) 주 1회 "기록 없는 파일" 점검: `community/` 아래에서 7일 넘은 파일 중 `file_name` 이 DB 에 없는 것을 지워요. 업로드 중 서버가 죽거나 회원 행이 실제 삭제된 경우를 잡아요. 위험도가 있어 기본은 **꺼 둠**(`app.upload.orphan-file-scan: false`).

### 사용자가 정해야 할 것 (8단계)
- **8-1.** 임시 이미지 보관 24시간 · 매시 정리 — 권장 그대로
- **8-2.** 기록 없는 파일 점검은 만들되 기본 꺼 둠 — 권장 그대로 / 만들지 않음

---

## 9단계. 테스트 · 문서 계획

### 단위 테스트 (백엔드, `./gradlew test`)
| 대상 | 항목 |
|---|---|
| `ImageProcessor` | JPEG · PNG · WEBP 시그니처 판별 / Content-Type 이 image/png 인 텍스트 파일 거부 / 시그니처만 맞고 깨진 파일 거부 / 가로세로 한도 초과 거부(디코딩 전) / 2048px 초과 축소 · 비율 유지 / **GPS EXIF 가 든 JPEG → 저장 결과에 EXIF(APP1) 없음** / Orientation 6 사진이 돌아가서 저장됨 / 알파 PNG → PNG, 불투명 → JPEG |
| `CommunityImageService.upload` (Mockito) | 정상 업로드 응답 / 탈퇴 회원 401 / 24시간 50장 · 임시 30장 초과 429 / 저장 후 INSERT 실패 시 파일 삭제 |
| `CommunityImageService.syncImages` | 새 이미지 연결 / 남의 이미지 거부 / 없는 이미지 거부 / 다른 글에 붙은 이미지 거부 / 글 10장 · 댓글 2장 초과 거부 / 같은 이미지 두 번 = 1장 / 수정으로 빠진 이미지 TEMP 로 / 외부 URL 표기는 무시 |
| `LocalStorageService` | `../` 가 든 키 거부 / 원자적 저장 / 없는 파일 삭제는 성공 취급 |
| `CommunityImageCleanupJob` | 24시간 지난 TEMP 삭제 · 안 지난 것 유지 / 대상 없는 ATTACHED 삭제 / 파일 삭제 실패 시 행 유지 |
| 보기 API (`@WebMvcTest` 또는 서비스) | TEMP · 공개 글 200 + 헤더(nosniff, Cache-Control) / 숨김 글 · 숨김 댓글 · 지워진 글 404 / 잘못된 이름 형식 404 |
| `MapperXmlLoadTest` | 새 `CommunityImageMapper.xml` 로딩 |

### 실제 호출로 확인 (2부 완료 조건 3)
1. 8080 이 이 브랜치의 Re:Solve 백엔드인지 확인 (사용자의 예전 서버면 별도 포트로 띄움, 워크트리에 `application-secret.yml` 이 있는지 확인)
2. smoke 계정으로 업로드 → 응답 `{imageId, url, width, height}` → 글 작성(표기 포함) → 상세 화면에 이미지 표시
3. 위치 정보가 든 사진 업로드 → 내려받은 파일에 EXIF 없음 확인
4. 수정으로 표기 제거 → 행이 TEMP · 대상 NULL → 글 삭제 → 다른 이미지 행이 대상 NULL
5. 거부: 텍스트 파일(.png 로 이름만 바꿈) 400 · 10MB 초과 413 · 다른 smoke 계정 이미지 표기로 글 작성 400 · 비로그인 업로드 401
6. 본문에 `![x](https://example.com/a.png)` · `![x](javascript:alert(1))` → 글자 그대로 보임, `<img>` 없음
7. 관리자 숨김 → 보기 API 404 → 숨김 해제 → 200
8. 정리 작업: 테스트용으로 `status_at` 를 25시간 전으로 바꾼 뒤 작업 실행 → 파일 · 행 삭제
9. 화면: 버튼 · 붙여넣기 · 끌어 놓기 · 진행 표시 · 실패 재시도, 375px

### `docs/api_spec.md` 반영
- 6장(F1314 ~ F1315)에 "이미지 업로드 `POST /api/community/images`", "이미지 보기 `GET /api/community/images/{fileName}`" 추가
- 게시글 · 댓글 작성/수정에 "본문 이미지 표기 규칙 · 개수 제한 · 새 오류 코드(`TOO_MANY_IMAGES`, `INVALID_IMAGE_REFERENCE`)" 추가
- 오류 코드 표에 `IMAGE_UPLOAD_LIMIT_EXCEEDED`, `IMAGE_NOT_FOUND` 추가

### 팀원에게 알릴 것
- 마이그레이션 실행
  ```bash
  mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/009_community_image.sql
  ```
- 설정 (`application.yml`, 기본값만 넣고 필요하면 환경 변수로)
  ```yaml
  app:
    upload:
      dir: ${UPLOAD_DIR:./uploads}         # 이미지 저장 폴더 (git 제외)
      max-board-images: 10
      max-comment-images: 2
      daily-limit: 50
      temp-limit: 30
      max-long-edge: 2048
      temp-retention-hours: 24
      cleanup-cron: "0 15 * * * *"
      orphan-file-scan: false
  ```
- `uploads/` 폴더는 git 에 올라가지 않아요. 다른 사람 DB 덤프에 있는 이미지는 파일이 없어 "이미지를 불러오지 못했어요" 로 보여요.
- 배포 환경에 리버스 프록시가 있다면 업로드 크기(nginx `client_max_body_size 10m`)와 `uploads/` 영구 보관(서버 교체 시 백업)을 챙겨야 해요.

### 영향 파일 (백엔드 · 문서)
- 새 파일: `domain/board/image/**`, `global/storage/**`, `global/config/SchedulingConfig.java`, `resources/mapper/board/CommunityImageMapper.xml`, `docs/migrations/009_community_image.sql`, 테스트들
- 수정: `BoardService`, `CommentService`(syncImages 호출), `SecurityConfig`(`PUBLIC_GET_PATHS`), `ErrorCode`(새 코드 4개), `application.yml`(`app.upload`), `build.gradle`(TwelveMonkeys — 승인 시), `.gitignore`(`uploads/`), `docs/schema.sql`, `docs/api_spec.md`

### 2부 커밋 순서 (예정)
1. `feat(db): 커뮤니티 이미지 community_image 테이블 · 009 마이그레이션 추가`
2. `feat(board): 이미지 저장소 인터페이스 · 로컬 디스크 구현 추가`
3. `feat(board): 커뮤니티 이미지 업로드 · 보기 API 추가`
4. `feat(board): 게시글 · 댓글 저장 시 본문 이미지 연결 검증`
5. `feat(frontend): 본문 이미지 표기 렌더링 (MathContent images)`
6. `feat(frontend): 글쓰기 · 댓글 이미지 버튼 · 붙여넣기 · 끌어 놓기 업로드`
7. `feat(board): 임시 · 삭제된 커뮤니티 이미지 정리 작업 추가`
8. `docs(api): 커뮤니티 이미지 API · 오류 코드 반영`

---

## 사용자가 정해야 할 것 — 전체 목록 (모두 권장안으로 확정)

| # | 항목 | 권장안 |
|---|---|---|
| 0-1 | 2부를 어느 브랜치에서 할지 | `feat/community-image`(main a67146e 기준, 좋아요 · 수식 툴바 이미 포함) 그대로 |
| 1-1 | 글당 · 댓글당 최대 장수 | 글 10장 · 댓글 2장 |
| 1-2 | 회원당 업로드 제한 | 24시간 50장 · 임시 30장 |
| 1-3 | 허용 형식 | JPG · PNG · WEBP, GIF · SVG 불허, HEIC 는 브라우저 변환만 |
| 2-1 | 저장 폴더 기본값 | `./uploads` (`UPLOAD_DIR` 로 변경 가능) |
| 2-2 | 이미지 캐시 시간 | 1시간 (숨김 반영 지연 최대 1시간) |
| 2-3 | 보기 API 비로그인 허용 | 허용 (게시글이 공개) |
| 3-1 | 테이블 구조 · FK | `community_image` 하나, 글 · 댓글 FK `ON DELETE SET NULL` |
| 3-2 | 마이그레이션 번호 | 009 |
| 4-1 | **새 라이브러리** | TwelveMonkeys `imageio-webp` 추가 (BSD-3, 약 1MB) |
| 4-2 | 서버 재인코딩 · 축소 | EXIF 제거 재인코딩, 긴 변 2048px, JPEG 0.85 / 알파는 PNG |
| 4-3 | 새 오류 코드 | `IMAGE_UPLOAD_LIMIT_EXCEEDED`, `IMAGE_NOT_FOUND`, `INVALID_IMAGE_REFERENCE`, `TOO_MANY_IMAGES` |
| 5-1 | 이미지 표기 방식 | 본문 안 `![설명](/api/community/images/….jpg)` |
| 5-2 | 한 이미지 여러 곳 사용 | 불가 (다시 업로드) |
| 5-3 | 숨긴 글 · 댓글 이미지 | 모두에게 404, 숨김 해제 시 복구 |
| 6-1 | 이미지 표시 범위 | 글 · 댓글 · 그 미리보기만 (`MathContent images` prop) |
| 6-2 | 표시 크기 | 최대 높이 480px + 누르면 크게 보기 |
| 7-1 | 브라우저 축소 | 긴 변 2048px, JPEG 0.85 (PNG 는 PNG) |
| 7-2 | 넣는 위치 | 이미지가 한 줄을 차지하게, 수식 안이면 줄 끝으로 |
| 7-3 | 댓글 입력 방식 | 버튼 · 붙여넣기 · 끌어 놓기 모두 |
| 8-1 | 임시 보관 · 정리 주기 | 24시간 · 매시 |
| 8-2 | 기록 없는 파일 점검 | 만들되 기본 꺼 둠 |
