package com.yeoksamunni.face.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

// /analyze가 준 사진과 얼굴 점
public record FaceRequest(
        @NotBlank(message = "사진이 없습니다")
        String image,
        @NotEmpty(message = "얼굴 점이 없습니다")
        List<List<Double>> landmarks
) {
}
