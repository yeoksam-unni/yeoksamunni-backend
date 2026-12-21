package com.yeoksamunni.recommend.service;

import com.yeoksamunni.catalog.dao.CatalogDao;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.recommend.dto.RecommendedProcedure;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RecommendServiceImpl implements RecommendService {

    private final CatalogDao catalogDao;

    @Override
    public List<RecommendedProcedure> recommend(List<EditItem> edits, Budget budget) {
        Set<String> codes = validateFilterCodes(edits);
        return RecommendCalculator.calculate(edits, budget == null ? Budget.EFFECT : budget,
                catalogDao.selectFilterProcedures(codes));
    }

    // 같은 필터 두 번, 없는 필터 코드 → 400
    private Set<String> validateFilterCodes(List<EditItem> edits) {
        Set<String> codes = new LinkedHashSet<>();
        for (EditItem edit : edits) {
            if (!codes.add(edit.filterCode())) {
                throw new BadRequestException("같은 필터가 두 번 들어왔습니다: " + edit.filterCode());
            }
        }
        Set<String> unknown = new HashSet<>(codes);
        catalogDao.selectExistingFilterCodes(codes).forEach(unknown::remove);
        if (!unknown.isEmpty()) {
            throw new BadRequestException("없는 필터입니다: " + String.join(", ", unknown));
        }
        return codes;
    }
}
