package com.yeoksamunni.face.dto;

import java.util.List;

// AI /mood/now, /mood/pursuit 응답. source가 fallback이면 준비된 문장
public record AiMood(String line, List<String> types, String source) {
}
