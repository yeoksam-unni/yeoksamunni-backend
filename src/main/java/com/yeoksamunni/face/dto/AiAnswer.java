package com.yeoksamunni.face.dto;

import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

// AI /rag/ask 응답 (시술 챗봇). maskedQuestion: 전화번호 등을 가린 질문
@JsonNaming(SnakeCaseStrategy.class)
public record AiAnswer(String status, List<Long> procedureIds, String answer,
                       List<Evidence> evidence, String maskedQuestion) {

    public record Evidence(List<Source> sources) {
    }

    @JsonNaming(SnakeCaseStrategy.class)
    public record Source(String sourceName, String sourceUrl) {
    }
}
