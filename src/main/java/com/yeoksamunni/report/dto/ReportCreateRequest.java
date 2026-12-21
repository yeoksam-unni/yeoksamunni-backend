package com.yeoksamunni.report.dto;

import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

// 리포트 저장 요청: 편집 기록 + 예산 선호 + 메모. 추천은 서버가 계산해서 같이 저장
public record ReportCreateRequest(
        @NotEmpty(message = "편집 기록이 비어 있습니다")
        @Size(max = 30, message = "편집 기록은 30개까지 저장할 수 있습니다")
        List<@Valid EditItem> edits,

        Budget budget,   // 없으면 EFFECT

        @Size(max = 1000, message = "메모는 1000자 이하로 입력해주세요")
        String memo
) {
}
