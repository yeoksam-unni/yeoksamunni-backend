package com.yeoksamunni.report.dto;

import jakarta.validation.constraints.Size;

// 소제목·메모 수정. 보내지 않은(null) 값은 그대로 둠
public record ReportUpdateRequest(
        @Size(min = 1, max = 50, message = "소제목은 1~50자로 입력해주세요")
        String title,
        @Size(max = 1000, message = "메모는 1000자 이하로 입력해주세요")
        String memo
) {
}
