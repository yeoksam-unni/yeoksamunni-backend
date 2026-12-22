package com.yeoksamunni.catalog.service;

import com.yeoksamunni.catalog.dao.CatalogDao;
import com.yeoksamunni.catalog.dto.*;
import com.yeoksamunni.common.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CatalogServiceImpl implements CatalogService {

    private final CatalogDao catalogDao;

    @Override
    public List<RegionResponse> getRegions() {
        // 부위 코드별로 필터를 묶음 (정렬 순서 유지)
        Map<String, List<FilterResponse>> filtersByRegion = new HashMap<>();
        for (FilterRow row : catalogDao.selectFiltersWithRegion()) {
            filtersByRegion.computeIfAbsent(row.getRegionCode(), k -> new ArrayList<>())
                    .add(toResponse(row));
        }

        List<RegionResponse> result = new ArrayList<>();
        for (RegionRow region : catalogDao.selectRegions()) {
            result.add(new RegionResponse(region.getCode(), region.getName(),
                    filtersByRegion.getOrDefault(region.getCode(), List.of())));
        }
        return result;
    }

    @Override
    public List<FilterResponse> getFiltersByRegion(String regionCode) {
        return catalogDao.selectFiltersByRegion(regionCode).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<FilterProcedureResponse> getProceduresByFilter(String filterCode) {
        if (catalogDao.countFilter(filterCode) == 0) {
            throw new NotFoundException("없는 필터입니다: " + filterCode);
        }
        return catalogDao.selectFilterProcedures(List.of(filterCode)).stream()
                .map(FilterProcedureResponse::from)
                .toList();
    }

    @Override
    public List<ProcedureOption> getProcedures() {
        return catalogDao.selectProcedures().stream()
                .map(p -> new ProcedureOption(p.getId(), p.getName(), p.getCategory(), p.getDurationText(), p.getDowntimeText()))
                .toList();
    }

    @Override
    public ProcedureDetailResponse getProcedure(Long id) {
        ProcedureRow row = catalogDao.selectProcedure(id);
        if (row == null) {
            throw new NotFoundException("없는 시술입니다: " + id);
        }
        return ProcedureDetailResponse.of(row, catalogDao.selectPrices(id));
    }

    private FilterResponse toResponse(FilterRow row) {
        return new FilterResponse(row.getCode(), row.getName(), row.getEngine(), row.isBrush());
    }
}
