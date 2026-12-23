CREATE TABLE IF NOT EXISTS member (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    email       VARCHAR(100) NOT NULL,
    password    VARCHAR(100) NOT NULL,  -- BCrypt 해시 (60자)
    nickname    VARCHAR(30)  NOT NULL,
    gender      CHAR(1)      NOT NULL,  -- F 여자, M 남자
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_member_email (email)
);

-- 비밀번호를 바꾼 시각. 이보다 먼저 로그인한 세션은 못 쓰게 함
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'member' AND column_name = 'password_changed_at') = 0,
    'ALTER TABLE member ADD COLUMN password_changed_at DATETIME(3) NULL',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

-- 게스트(둘러보기)는 이메일·비밀번호·성별이 없음. 가입하면 같은 줄을 정식 회원으로 바꿈
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'member' AND column_name = 'is_guest') = 0,
    'ALTER TABLE member
        MODIFY email    VARCHAR(100) NULL,
        MODIFY password VARCHAR(100) NULL,
        MODIFY gender   CHAR(1)      NULL,
        ADD COLUMN is_guest TINYINT(1) NOT NULL DEFAULT 0',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

-- 카카오톡으로 리포트를 보낼 때 쓸 전화번호. 숫자만 저장. 가입할 때 필수이고, 게스트는 가입할 때 받으므로 NULL
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'member' AND column_name = 'phone') = 0,
    'ALTER TABLE member ADD COLUMN phone VARCHAR(11) NULL',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

-- 가입할 때 개인정보 수집·이용에 동의한 시각
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'member' AND column_name = 'privacy_agreed_at') = 0,
    'ALTER TABLE member ADD COLUMN privacy_agreed_at DATETIME NULL',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

-- 게스트가 AI 기능을 쓴 횟수. feature는 GuestFeature 이름
CREATE TABLE IF NOT EXISTS guest_usage (
    member_id BIGINT      NOT NULL,
    feature   VARCHAR(20) NOT NULL,
    used      INT         NOT NULL DEFAULT 0,
    PRIMARY KEY (member_id, feature),
    CONSTRAINT fk_gu_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- 회원과 게스트가 크레딧 없는 AI 기능을 하루에 쓴 횟수. feature는 DailyFeature 이름
CREATE TABLE IF NOT EXISTS daily_usage (
    member_id BIGINT      NOT NULL,
    feature   VARCHAR(20) NOT NULL,
    used_date DATE        NOT NULL,
    used      INT         NOT NULL DEFAULT 0,
    PRIMARY KEY (member_id, feature),
    CONSTRAINT fk_du_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- 로그인 세션 (Spring Session이 정한 구조 그대로. 이름과 컬럼을 바꾸지 말 것)
CREATE TABLE IF NOT EXISTS SPRING_SESSION (
    PRIMARY_ID            CHAR(36)     NOT NULL,
    SESSION_ID            CHAR(36)     NOT NULL,
    CREATION_TIME         BIGINT       NOT NULL,
    LAST_ACCESS_TIME      BIGINT       NOT NULL,
    MAX_INACTIVE_INTERVAL INT          NOT NULL,
    EXPIRY_TIME           BIGINT       NOT NULL,
    PRINCIPAL_NAME        VARCHAR(100) NULL,
    CONSTRAINT SPRING_SESSION_PK PRIMARY KEY (PRIMARY_ID),
    UNIQUE KEY SPRING_SESSION_IX1 (SESSION_ID),
    KEY SPRING_SESSION_IX2 (EXPIRY_TIME),
    KEY SPRING_SESSION_IX3 (PRINCIPAL_NAME)
) ENGINE = InnoDB ROW_FORMAT = DYNAMIC;

CREATE TABLE IF NOT EXISTS SPRING_SESSION_ATTRIBUTES (
    SESSION_PRIMARY_ID CHAR(36)     NOT NULL,
    ATTRIBUTE_NAME     VARCHAR(200) NOT NULL,
    ATTRIBUTE_BYTES    BLOB         NOT NULL,
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_PK PRIMARY KEY (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_FK FOREIGN KEY (SESSION_PRIMARY_ID) REFERENCES SPRING_SESSION (PRIMARY_ID) ON DELETE CASCADE
) ENGINE = InnoDB ROW_FORMAT = DYNAMIC;

-- 이메일 인증 코드. 코드는 BCrypt 해시로만 저장하고 가장 최근 것만 쓸 수 있음
CREATE TABLE IF NOT EXISTS email_verification (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    email       VARCHAR(100) NOT NULL,
    purpose     VARCHAR(20)  NOT NULL,                 -- SIGNUP / PASSWORD_RESET
    code_hash   VARCHAR(100) NOT NULL,
    expires_at  DATETIME     NOT NULL,                 -- 만든 뒤 10분
    attempts    INT          NOT NULL DEFAULT 0,       -- 5가 되면 못 씀
    used_at     DATETIME     NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ev_email (email, purpose, id),
    KEY idx_ev_created (created_at)
);

-- 발송 상태: PENDING(보내는 중) / SENT / FAILED. 화면이 GET /api/auth/email/status 로 확인
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'email_verification' AND column_name = 'send_status') = 0,
    'ALTER TABLE email_verification
        ADD COLUMN send_status VARCHAR(10) NOT NULL DEFAULT ''PENDING'',
        ADD COLUMN sent_at     DATETIME    NULL',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

-- 메일 발송 한도. 한 줄을 조건부 UPDATE 해서 동시에 눌러도 한도를 넘지 않음. email이 '*'인 줄은 서비스 전체
CREATE TABLE IF NOT EXISTS email_send_limit (
    email        VARCHAR(100) NOT NULL,
    sent_date    DATE         NOT NULL,
    sent_count   INT          NOT NULL DEFAULT 0,
    last_sent_at DATETIME     NULL,
    PRIMARY KEY (email)
);

-- =========================================================
-- 매핑표 (부위 → 편집 필터 → 시술). 데이터는 data.sql
-- =========================================================

-- 얼굴 부위 (클릭 판정 결과와 이름을 맞춰야 함)
CREATE TABLE IF NOT EXISTS region (
    code        VARCHAR(30)  NOT NULL,
    name        VARCHAR(30)  NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (code)
);

-- 편집 필터 (F1_jaw_lift 등). engine: SHAPE(형태) / SHADING(명암) / SKIN(피부)
CREATE TABLE IF NOT EXISTS edit_filter (
    code        VARCHAR(40)  NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    engine      VARCHAR(20)  NOT NULL,
    brush       TINYINT(1)   NOT NULL DEFAULT 0,  -- 1이면 브러시로 칠하는 필터
    sort_order  INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (code)
);

-- 필터 ↔ 부위 (한 필터가 여러 부위에 걸칠 수 있음)
CREATE TABLE IF NOT EXISTS filter_region (
    filter_code VARCHAR(40)  NOT NULL,
    region_code VARCHAR(30)  NOT NULL,
    PRIMARY KEY (filter_code, region_code),
    CONSTRAINT fk_fr_filter FOREIGN KEY (filter_code) REFERENCES edit_filter (code),
    CONSTRAINT fk_fr_region FOREIGN KEY (region_code) REFERENCES region (code)
);

-- 시술 (procedure는 MySQL 예약어라 procedure_info)
-- pick_group: 같은 효과의 경쟁 시술 묶음. 같은 그룹은 추천에 대표 1개만, NULL이면 각각 표시
CREATE TABLE IF NOT EXISTS procedure_info (
    id            BIGINT       NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    category      VARCHAR(30)  NOT NULL,
    pick_group    VARCHAR(30)  NULL,
    effect        VARCHAR(255) NOT NULL,
    duration_text VARCHAR(100) NULL,
    sessions_text VARCHAR(100) NULL,
    downtime_text VARCHAR(100) NULL,
    PRIMARY KEY (id)
);

-- 시술 가격 옵션 (국산/수입 등). 단위: 만원
CREATE TABLE IF NOT EXISTS procedure_price (
    id            BIGINT       NOT NULL,
    procedure_id  BIGINT       NOT NULL,
    option_name   VARCHAR(30)  NOT NULL,
    products      VARCHAR(100) NULL,
    basis         VARCHAR(255) NULL,
    total_min     INT          NOT NULL,
    total_max     INT          NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_price_procedure FOREIGN KEY (procedure_id) REFERENCES procedure_info (id)
);

-- 필터 → 시술 연결과 가중치
-- cond_type: NULL(항상) / STRENGTH_GTE(강도 cond_value 이상) / STRENGTH_LT(미만) / BUDGET(VALUE=가성비, EFFECT=효과 위주)
CREATE TABLE IF NOT EXISTS filter_procedure (
    id            BIGINT       NOT NULL,
    filter_code   VARCHAR(40)  NOT NULL,
    procedure_id  BIGINT       NOT NULL,
    weight        DECIMAL(4,2) NOT NULL,
    cond_type     VARCHAR(20)  NULL,
    cond_value    VARCHAR(20)  NULL,
    PRIMARY KEY (id),
    KEY idx_fp_filter (filter_code),
    CONSTRAINT fk_fp_filter    FOREIGN KEY (filter_code)  REFERENCES edit_filter (code),
    CONSTRAINT fk_fp_procedure FOREIGN KEY (procedure_id) REFERENCES procedure_info (id)
);

-- =========================================================
-- 상담 리포트 (사진은 저장하지 않고 편집 기록과 추천 결과만)
-- =========================================================

CREATE TABLE IF NOT EXISTS report (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    member_id   BIGINT       NOT NULL,
    budget      VARCHAR(10)  NOT NULL,                -- VALUE(가성비) / EFFECT(효과 위주)
    memo        VARCHAR(1000) NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_report_member (member_id, created_at),
    CONSTRAINT fk_report_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- 리포트에 쓰인 편집 기록 (필터와 강도)
CREATE TABLE IF NOT EXISTS report_edit (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    report_id   BIGINT       NOT NULL,
    filter_code VARCHAR(40)  NOT NULL,
    strength    DECIMAL(4,2) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_re_report FOREIGN KEY (report_id)   REFERENCES report (id) ON DELETE CASCADE,
    CONSTRAINT fk_re_filter FOREIGN KEY (filter_code) REFERENCES edit_filter (code)
);

-- 저장 시점의 추천 결과 스냅샷. alternative_of가 NULL이면 대표 추천, 값이 있으면 그 시술의 대안
CREATE TABLE IF NOT EXISTS report_procedure (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    report_id      BIGINT       NOT NULL,
    procedure_id   BIGINT       NOT NULL,
    score          DECIMAL(6,2) NOT NULL,
    rank_no        INT          NOT NULL,
    alternative_of BIGINT       NULL,
    reason_filters VARCHAR(500) NULL,   -- 점수에 기여한 필터 코드 (쉼표 구분, 대표 추천만)
    PRIMARY KEY (id),
    CONSTRAINT fk_rp_report    FOREIGN KEY (report_id)    REFERENCES report (id) ON DELETE CASCADE,
    CONSTRAINT fk_rp_procedure FOREIGN KEY (procedure_id) REFERENCES procedure_info (id)
);

-- 이미 만들어진 report 테이블에 새 컬럼 추가 (컬럼이 없을 때만 실행됨. 직접 ALTER 할 필요 없음)
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'report' AND column_name = 'title') = 0,
    'ALTER TABLE report
        ADD COLUMN title         VARCHAR(50)  NULL AFTER member_id,
        ADD COLUMN face_shape    VARCHAR(40)  NULL,
        ADD COLUMN now_mood      VARCHAR(100) NULL,
        ADD COLUMN pursuit_types VARCHAR(20)  NULL,
        ADD COLUMN pursuit_line  VARCHAR(100) NULL,
        ADD COLUMN pursuit_retry INT          NOT NULL DEFAULT 0,
        ADD COLUMN summary       VARCHAR(500) NULL',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'report_procedure' AND column_name = 'level') = 0,
    'ALTER TABLE report_procedure
        ADD COLUMN level      VARCHAR(10)  NULL,
        ADD COLUMN reason     VARCHAR(300) NULL,
        ADD COLUMN cost_text  VARCHAR(50)  NULL,
        ADD COLUMN cost_basis VARCHAR(100) NULL',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

-- 리포트 생성 요청 키: 같은 요청이 여러 번 와도 한 번만 처리
CREATE TABLE IF NOT EXISTS report_request (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    member_id    BIGINT      NOT NULL,
    request_key  VARCHAR(64) NOT NULL,
    body_hash    CHAR(64)    NOT NULL,                  -- 같은 키에 다른 내용이 왔는지 확인
    status       VARCHAR(12) NOT NULL,                  -- PROCESSING, COMPLETED, FAILED
    report_id    BIGINT      NULL,
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_request (member_id, request_key),
    CONSTRAINT fk_report_request_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- 리포트 링크를 보낸 기록. 받는 주소는 가린 것만, 링크 토큰은 SHA-256 해시만 저장
CREATE TABLE IF NOT EXISTS report_send (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    member_id    BIGINT       NOT NULL,
    report_id    BIGINT       NOT NULL,
    request_key  VARCHAR(64)  NOT NULL,
    channel      VARCHAR(10)  NOT NULL,                 -- EMAIL (나중에 ALIMTALK)
    recipient    VARCHAR(110) NOT NULL,                 -- 가린 주소
    status       VARCHAR(10)  NOT NULL DEFAULT 'PENDING', -- PENDING / SENT / FAILED
    account      VARCHAR(10)  NULL,                     -- 보낸 계정: PRIMARY(기본) / BACKUP(예비)
    token_hash   CHAR(64)     NOT NULL,
    expires_at   DATETIME     NOT NULL,                 -- 만든 뒤 24시간
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at  DATETIME     NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_report_send_request (member_id, request_key),
    UNIQUE KEY uk_report_send_token (token_hash),
    KEY idx_report_send_report (report_id, id),
    KEY idx_report_send_created (created_at),
    CONSTRAINT fk_report_send_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_report_send_report FOREIGN KEY (report_id) REFERENCES report (id) ON DELETE CASCADE
);

-- 리포트에 대한 챗봇 대화. question은 전화번호·이메일 등을 가린 질문
CREATE TABLE IF NOT EXISTS chat_message (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    report_id     BIGINT        NOT NULL,
    question      VARCHAR(500)  NOT NULL,
    answer        TEXT          NOT NULL,
    status        VARCHAR(20)   NOT NULL,               -- ok / urgent / consult / clarify / insufficient / price_db
    procedure_ids VARCHAR(200)  NULL,                   -- 답변에 나온 시술 id (쉼표 구분)
    sources       TEXT          NULL,                   -- 출처. 한 줄에 하나씩 "이름<탭>주소"
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_chat_report FOREIGN KEY (report_id) REFERENCES report (id) ON DELETE CASCADE
);

-- 질문 요청 키: 같은 질문이 다시 와도 답과 차감은 한 번만
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'chat_message' AND column_name = 'request_key') = 0,
    'ALTER TABLE chat_message
        ADD COLUMN request_key VARCHAR(64) NULL,
        ADD UNIQUE KEY uk_chat_request (report_id, request_key)',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

-- 최종 리포트의 '피부과에서 물어볼 질문'. basic이 1이면 챗봇 질문이 없어서 넣은 기본 질문
CREATE TABLE IF NOT EXISTS report_question (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    report_id  BIGINT       NOT NULL,
    question   VARCHAR(500) NOT NULL,
    basic      TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_rq_report FOREIGN KEY (report_id) REFERENCES report (id) ON DELETE CASCADE
);

-- =========================================================
-- 시술 일정 (캘린더)
-- =========================================================

CREATE TABLE IF NOT EXISTS schedule (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    member_id    BIGINT       NOT NULL,
    procedure_id BIGINT       NULL,                     -- 목록에 없는 일정이면 NULL
    title        VARCHAR(50)  NULL,                     -- 직접 쓴 이름. NULL이면 '시술 이름 + 상담'으로 보여줌
    scheduled_at DATETIME     NOT NULL,
    memo         VARCHAR(500) NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_schedule_member (member_id, scheduled_at),
    CONSTRAINT fk_schedule_member    FOREIGN KEY (member_id)    REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_schedule_procedure FOREIGN KEY (procedure_id) REFERENCES procedure_info (id)
);

-- 예전 schedule 테이블: title을 비울 수 있게 바꾸고, 자동으로 채워졌던 이름은 비움 (시술 이름이 바뀌면 같이 바뀌도록)
SET @ddl = IF((SELECT IS_NULLABLE FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'schedule' AND column_name = 'title') = 'NO',
    'ALTER TABLE schedule MODIFY title VARCHAR(50) NULL',
    'DO 0');
PREPARE modify_title FROM @ddl;
EXECUTE modify_title;
DEALLOCATE PREPARE modify_title;

UPDATE schedule s JOIN procedure_info p ON p.id = s.procedure_id
SET s.title = NULL
WHERE s.title = CONCAT(p.name, ' 상담');

-- =========================================================
-- 수다방 (시술 정보 공유 게시판)
-- =========================================================

CREATE TABLE IF NOT EXISTS post (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    member_id    BIGINT       NOT NULL,
    procedure_id BIGINT       NULL,                     -- NULL이면 자유 수다
    title        VARCHAR(100) NOT NULL,
    content      VARCHAR(3000) NOT NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_post_procedure (procedure_id, id),
    CONSTRAINT fk_post_member    FOREIGN KEY (member_id)    REFERENCES member (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_procedure FOREIGN KEY (procedure_id) REFERENCES procedure_info (id)
);

-- 글이 올라간 곳: TALK(수다방) / QUESTION(발표 질문함)
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = DATABASE() AND table_name = 'post' AND column_name = 'board') = 0,
    'ALTER TABLE post
        ADD COLUMN board VARCHAR(10) NOT NULL DEFAULT ''TALK'',
        ADD KEY idx_post_board (board, id)',
    'DO 0');
PREPARE add_columns FROM @ddl;
EXECUTE add_columns;
DEALLOCATE PREPARE add_columns;

CREATE TABLE IF NOT EXISTS post_comment (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    post_id    BIGINT       NOT NULL,
    member_id  BIGINT       NOT NULL,
    content    VARCHAR(500) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_comment_post   FOREIGN KEY (post_id)   REFERENCES post (id)   ON DELETE CASCADE,
    CONSTRAINT fk_comment_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- =========================================================
-- 크레딧과 테스트 결제
-- =========================================================

-- 크레딧 원장. 추가만 하고 고치지 않음. 잔액은 amount 합계 (잔액 컬럼을 따로 두지 않음)
CREATE TABLE IF NOT EXISTS credit_ledger (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    member_id  BIGINT      NOT NULL,
    type       VARCHAR(10) NOT NULL,                    -- CHARGE(충전) / USE(사용) / REFUND(환불) / GRANT(지급)
    amount     INT         NOT NULL,                    -- USE는 음수
    reason     VARCHAR(20) NOT NULL,                    -- report, chat, pursuit, payment, signup, guest
    ref_id     VARCHAR(80) NOT NULL,                    -- use:{credit_use.id}:{attempt}, order:{order_id}, signup:{회원 id}
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_credit_ledger_ref (type, ref_id),     -- 같은 일로 두 번 충전·차감·환불되지 않게
    KEY idx_credit_ledger_member (member_id, id),
    CONSTRAINT fk_credit_ledger_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- AI 호출 한 건의 진행 상태. 차감한 뒤 서버가 죽으면 PROCESSING으로 남아서 나중에 환불함
CREATE TABLE IF NOT EXISTS credit_use (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    member_id   BIGINT      NOT NULL,
    feature     VARCHAR(20) NOT NULL,                   -- CreditFeature 이름
    request_key VARCHAR(64) NOT NULL,                   -- 같은 키의 재전송은 한 번만 차감
    status      VARCHAR(12) NOT NULL,                   -- PROCESSING / DONE / REFUNDED
    cost        INT         NOT NULL,
    reason      VARCHAR(20) NOT NULL,
    attempt     INT         NOT NULL DEFAULT 1,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_credit_use_key (member_id, feature, request_key),
    KEY idx_credit_use_status (status, updated_at),
    CONSTRAINT fk_credit_use_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);

-- 충전 주문. 금액과 크레딧은 서버가 정해서 저장하고, 승인할 때 화면이 보낸 금액과 비교함
CREATE TABLE IF NOT EXISTS payment_order (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    order_id           VARCHAR(64)  NOT NULL,
    member_id          BIGINT       NOT NULL,
    product_code       VARCHAR(20)  NOT NULL,
    amount             INT          NOT NULL,           -- 원
    credits            INT          NOT NULL,
    status             VARCHAR(12)  NOT NULL,           -- READY → CONFIRMING(토스 승인 중이거나 결과를 모름) → DONE / FAILED
    payment_key        VARCHAR(200) NULL,
    fail_code          VARCHAR(60)  NULL,
    fail_message       VARCHAR(200) NULL,
    confirm_started_at DATETIME     NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_order (order_id),
    UNIQUE KEY uk_payment_key (payment_key),
    KEY idx_payment_status (status, confirm_started_at),
    CONSTRAINT fk_payment_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);
