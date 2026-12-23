package com.yeoksamunni.guest;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 게스트가 쓸 수 있는 횟수를 세는 AI 기능. path는 컨트롤러 매핑과 같아야 함 (테스트로 확인)
@Getter
@RequiredArgsConstructor
public enum GuestFeature {
    REPORT("POST", "/api/reports", "리포트 만들기"),
    PURSUIT("PUT", "/api/reports/{reportId}/pursuit", "추구미 문장 바꾸기"),
    CHAT("POST", "/api/reports/{reportId}/chat", "챗봇 질문"),
    QUESTIONS("POST", "/api/reports/{reportId}/questions", "상담 질문 정리"),
    FORTUNE("POST", "/api/faces/fortune", "관상 보기"),
    ANALYZE("POST", "/api/faces/analyze", "사진 분석"),
    CHUGUMI("POST", "/api/faces/chugumi", "추구미 사진 분석");

    private final String method;
    private final String path;
    private final String label;

    // path는 주소가 아니라 Spring이 고른 매핑 (주소를 다르게 적어서 피할 수 없음)
    static GuestFeature of(String method, Object path) {
        for (GuestFeature feature : values()) {
            if (feature.method.equals(method) && feature.path.equals(path)) {
                return feature;
            }
        }
        return null;
    }
}
