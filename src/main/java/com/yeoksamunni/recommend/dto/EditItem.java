package com.yeoksamunni.recommend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// 편집 기록 한 개: 어떤 필터를 얼마나 세게 적용했는지
// TODO 주미님 편집기 강도 범위 확인 (지금은 0~10 가정. 매핑표 조건이 "강도 3 이상", "강도 5 이상" 기준)
public record EditItem(
        @NotBlank(message = "필터 코드를 입력해주세요")
        String filterCode,

        @NotNull(message = "강도를 입력해주세요")
        @DecimalMin(value = "0", message = "강도는 0 이상이어야 합니다")
        @DecimalMax(value = "10", message = "강도는 10 이하여야 합니다")
        BigDecimal strength
) {
}
