package com.yeoksamunni.catalog.controller;

import com.yeoksamunni.catalog.dto.FilterProcedureResponse;
import com.yeoksamunni.catalog.dto.FilterResponse;
import com.yeoksamunni.catalog.dto.ProcedureDetailResponse;
import com.yeoksamunni.catalog.dto.ProcedureOption;
import com.yeoksamunni.catalog.dto.RegionResponse;
import com.yeoksamunni.catalog.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// 매핑표 조회 (로그인 불필요 - WebConfig에서 제외)
@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    // 부위 전체 + 부위별 필터
    @GetMapping("/regions")
    public List<RegionResponse> regions() {
        return catalogService.getRegions();
    }

    // 부위 하나를 눌렀을 때 띄울 필터 목록
    @GetMapping("/regions/{regionCode}/filters")
    public List<FilterResponse> filtersByRegion(@PathVariable String regionCode) {
        return catalogService.getFiltersByRegion(regionCode);
    }

    // 필터에 연결된 시술 (가중치·조건 포함)
    @GetMapping("/filters/{filterCode}/procedures")
    public List<FilterProcedureResponse> proceduresByFilter(@PathVariable String filterCode) {
        return catalogService.getProceduresByFilter(filterCode);
    }

    // 시술 전체 목록 (캘린더, 수다방에서 고를 때)
    @GetMapping("/procedures")
    public List<ProcedureOption> procedures() {
        return catalogService.getProcedures();
    }

    // 시술 상세 + 가격 옵션
    @GetMapping("/procedures/{id}")
    public ProcedureDetailResponse procedure(@PathVariable Long id) {
        return catalogService.getProcedure(id);
    }
}
