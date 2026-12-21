package com.yeoksamunni.report.dto;

import jakarta.validation.constraints.Size;

public record ReportMemoRequest(
        @Size(max = 1000, message = "메모는 1000자 이하로 입력해주세요")
        String memo
) {
}
