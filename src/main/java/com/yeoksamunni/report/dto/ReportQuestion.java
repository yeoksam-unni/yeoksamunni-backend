package com.yeoksamunni.report.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 피부과에서 물어볼 질문. basic이면 챗봇 질문이 없어서 넣은 기본 질문
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReportQuestion {
    private String question;
    private boolean basic;
}
