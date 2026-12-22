package com.yeoksamunni.face.dto;

import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.Map;

// AI /face-shape 응답 중 쓰는 값만
@JsonNaming(SnakeCaseStrategy.class)
public record AiFaceShape(boolean frontal, String retake, Shape faceShape, Map<String, Double> features) {

    // mixedWith: 두 얼굴형의 중간이면 다른 쪽 이름
    @JsonNaming(SnakeCaseStrategy.class)
    public record Shape(String shape, String desc, String mixedWith) {
    }
}
