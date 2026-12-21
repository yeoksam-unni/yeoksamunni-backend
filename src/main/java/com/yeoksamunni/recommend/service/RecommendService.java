package com.yeoksamunni.recommend.service;

import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.recommend.dto.RecommendedProcedure;

import java.util.List;

public interface RecommendService {

    // 편집 기록 → 추천 시술 목록 (저장하지 않음)
    List<RecommendedProcedure> recommend(List<EditItem> edits, Budget budget);
}
