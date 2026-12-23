package com.yeoksamunni.usage;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 크레딧을 쓰지 않아서 하루 횟수로 막는 AI 기능. path는 컨트롤러 매핑과 같아야 함 (테스트로 확인)
// 리포트, 챗봇, 다른 문장 보기는 크레딧이 막아 주므로 없음
@Getter
@RequiredArgsConstructor
public enum DailyFeature {
    QUESTIONS("POST", "/api/reports/{reportId}/questions", "상담 질문 정리"),
    FORTUNE("POST", "/api/faces/fortune", "관상 보기"),
    ANALYZE("POST", "/api/faces/analyze", "사진 분석"),
    CHUGUMI("POST", "/api/faces/chugumi", "추구미 사진 분석"),
    RENDER("POST", "/api/faces/render", "얼굴 보정");

    private final String method;
    private final String path;
    private final String label;

    // path는 주소가 아니라 Spring이 고른 매핑 (주소를 다르게 적어서 피할 수 없음)
    static DailyFeature of(String method, Object path) {
        for (DailyFeature feature : values()) {
            if (feature.method.equals(method) && feature.path.equals(path)) {
                return feature;
            }
        }
        return null;
    }
}
