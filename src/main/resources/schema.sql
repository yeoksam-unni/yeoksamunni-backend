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
