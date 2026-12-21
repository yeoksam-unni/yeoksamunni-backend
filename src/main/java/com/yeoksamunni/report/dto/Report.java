package com.yeoksamunni.report.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// report 테이블 한 줄
@Getter
@Setter
@NoArgsConstructor
public class Report {
    private Long id;
    private Long memberId;
    private String budget;
    private String memo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
