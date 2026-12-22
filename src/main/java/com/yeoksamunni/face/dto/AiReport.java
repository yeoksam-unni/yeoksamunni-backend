package com.yeoksamunni.face.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// AI /report 응답: 추천 시술 + 시술별 이유 + 전체 요약
public record AiReport(List<Item> recommendations, Map<String, String> reasons, String summary) {

    public record Item(String procedure, BigDecimal score, String level, Cost cost,
                       List<Because> because, List<Alternative> alternatives) {
    }

    public record Cost(String text, String basis) {
    }

    public record Because(String filter) {
    }

    public record Alternative(String procedure, BigDecimal score) {
    }
}
