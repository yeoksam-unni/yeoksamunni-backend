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
    private String title;
    private String budget;
    private String memo;
    private String faceShape;
    private String nowMood;
    private String pursuitTypes;    // 쉼표 구분
    private String pursuitLine;
    private int pursuitRetry;       // '다른 문장 보기'를 누른 횟수
    private String summary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
