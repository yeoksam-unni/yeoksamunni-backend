package com.yeoksamunni.report.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

// 추구미 수정. line이 있으면 직접 쓴 문장을 저장, 없으면 types 분위기로 AI가 다시 씀
public record PursuitRequest(
        @Size(min = 1, max = 2, message = "분위기는 1~2개를 골라주세요")
        List<String> types,
        @Size(max = 60, message = "추구미 문장은 60자 이하로 입력해주세요")
        String line
) {
}
