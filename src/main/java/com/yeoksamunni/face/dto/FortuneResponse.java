package com.yeoksamunni.face.dto;

import java.util.List;

// 재미로 보는 관상 결과
// lookalike: 닮은 연예인. AI 서버에 연예인 표가 없거나 실패하면 null
public record FortuneResponse(String faceShape, String title, String summary, List<Reading> readings,
                              Lookalike lookalike, String notice) {

    public record Reading(String part, String text) {
    }

    // faceType: 가장 닮은 연예인의 얼굴상, typeText: 그 얼굴상 풀이
    public record Lookalike(String faceType, String typeText, List<Celeb> celebs) {
    }

    public record Celeb(String name, String type, int score) {
    }
}
