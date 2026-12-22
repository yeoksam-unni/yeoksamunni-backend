package com.yeoksamunni.report.dto;

import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

// 리포트 생성 요청. 추천·추구미·요약은 서버가 AI에 물어봐서 채움
public record ReportCreateRequest(
        @NotEmpty(message = "편집 기록이 비어 있습니다")
        @Size(max = 30, message = "편집 기록은 30개까지 저장할 수 있습니다")
        List<@Valid EditItem> edits,
        Budget budget,   // 없으면 EFFECT
        @Size(max = 50, message = "소제목은 50자 이하로 입력해주세요")
        String title,    // 없으면 "나의 디자인"
        @Size(max = 1000, message = "메모는 1000자 이하로 입력해주세요")
        String memo,
        Map<String, BigDecimal> areas,      // 브러시 필터로 칠한 면적 (/render 응답 값)
        String image,                       // 원본 사진과 얼굴 점: 얼굴형을 볼 때만 쓰고 저장하지 않음
        List<List<Double>> landmarks,
        Boolean moodConsent                 // 원본 사진을 외부 AI로 보내는 데 동의했는지
) {
}
