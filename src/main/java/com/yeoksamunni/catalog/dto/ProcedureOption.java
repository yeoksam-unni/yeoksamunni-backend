package com.yeoksamunni.catalog.dto;

// 시술 고르기 목록 (캘린더, 수다방)
public record ProcedureOption(Long id, String name, String category, String durationText, String downtimeText) {
}
