package com.yeoksamunni.catalog.service;

import com.yeoksamunni.catalog.dto.FilterProcedureResponse;
import com.yeoksamunni.catalog.dto.FilterResponse;
import com.yeoksamunni.catalog.dto.ProcedureDetailResponse;
import com.yeoksamunni.catalog.dto.ProcedureOption;
import com.yeoksamunni.catalog.dto.RegionResponse;

import java.util.List;

public interface CatalogService {

    // 부위 전체 + 부위별 필터 (편집 화면 첫 로딩에 한 번)
    List<RegionResponse> getRegions();

    List<FilterResponse> getFiltersByRegion(String regionCode);

    List<FilterProcedureResponse> getProceduresByFilter(String filterCode);

    List<ProcedureOption> getProcedures();

    ProcedureDetailResponse getProcedure(Long id);
}
