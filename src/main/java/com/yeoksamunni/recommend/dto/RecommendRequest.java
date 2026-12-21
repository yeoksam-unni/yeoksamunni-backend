package com.yeoksamunni.recommend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RecommendRequest(
        @NotEmpty(message = "편집 기록이 비어 있습니다")
        @Size(max = 30, message = "편집 기록은 30개까지 보낼 수 있습니다")
        List<@Valid EditItem> edits,

        Budget budget   // 없으면 EFFECT
) {
}
