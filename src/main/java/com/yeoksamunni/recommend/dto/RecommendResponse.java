package com.yeoksamunni.recommend.dto;

import java.util.List;

public record RecommendResponse(Budget budget, List<RecommendedProcedure> recommendations) {
}
