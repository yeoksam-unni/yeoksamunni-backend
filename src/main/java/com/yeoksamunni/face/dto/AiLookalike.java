package com.yeoksamunni.face.dto;

import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

// AI /lookalike 응답: 가장 닮은 연예인(닮은 순)과 1위의 얼굴상
@JsonNaming(SnakeCaseStrategy.class)
public record AiLookalike(String faceType, List<Match> matches) {

    // similarity: ArcFace 코사인 유사도, score: 화면용 닮은 정도 0~99
    public record Match(String name, String type, double similarity, int score) {
    }
}
