package com.yeoksamunni.catalog.dao;

import com.yeoksamunni.catalog.dto.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface CatalogDao {

    List<RegionRow> selectRegions();

    // 필터 + 부위 코드 (필터가 부위 여러 개에 걸치면 여러 줄)
    List<FilterRow> selectFiltersWithRegion();

    List<FilterRow> selectFiltersByRegion(String regionCode);

    int countFilter(String filterCode);

    // 존재하는 필터 코드만 골라서 돌려줌 (리포트 저장 전 검증용)
    List<String> selectExistingFilterCodes(@Param("codes") Collection<String> codes);

    // 필터들에 연결된 시술 + 가중치·조건 (추천 계산용)
    List<FilterProcedureRow> selectFilterProcedures(@Param("codes") Collection<String> codes);

    List<ProcedureRow> selectProcedures();

    ProcedureRow selectProcedure(Long id);

    List<PriceRow> selectPrices(Long procedureId);
}
