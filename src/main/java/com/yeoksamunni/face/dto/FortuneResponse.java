package com.yeoksamunni.face.dto;

import java.util.List;

// 재미로 보는 관상 결과
public record FortuneResponse(String faceShape, String title, String summary, List<Reading> readings, String notice) {

    public record Reading(String part, String text) {
    }
}
