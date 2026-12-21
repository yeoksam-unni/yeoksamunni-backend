package com.yeoksamunni.catalog.dto;

import java.util.List;

// 부위 하나와 그 부위에서 쓸 수 있는 필터 목록 (화면의 "부위 클릭 → 필터 메뉴")
public record RegionResponse(String code, String name, List<FilterResponse> filters) {
}
