package com.yeoksamunni.face.dto;

import java.util.List;

// AI /report/questions 응답: 피부과에서 물어볼 질문
public record AiQuestions(List<Item> questions) {

    public record Item(String question, List<String> procedures) {
    }
}
