package com.yeoksamunni.recommend.service;

import com.yeoksamunni.catalog.dto.FilterProcedureRow;
import com.yeoksamunni.catalog.dto.ProcedureSummary;
import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.recommend.dto.RecommendedProcedure;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * 규칙 기반 시술 추천 계산 (DB 없이 동작 → 단위 테스트 가능)
 *
 * 1. 편집마다 연결된 시술을 찾고, 조건(강도·예산)이 맞는 줄만 사용
 * 2. 점수 = 가중치 × 강도. 같은 시술이 여러 필터에 걸리면 합산 (예: 온다리프팅 = F1 + F2)
 * 3. pick_group이 같은 시술은 대표 1개만, 나머지는 대안
 * 4. 점수 높은 순 정렬
 */
public final class RecommendCalculator {

    private static final BigDecimal VALUE_THRESHOLD = new BigDecimal("0.5");

    private RecommendCalculator() {
    }

    public static List<RecommendedProcedure> calculate(List<EditItem> edits, Budget budget,
                                                       List<FilterProcedureRow> rows) {
        Map<String, BigDecimal> strengthByFilter = new HashMap<>();
        for (EditItem edit : edits) {
            strengthByFilter.put(edit.filterCode(), edit.strength());
        }

        // 시술별 점수와 근거 필터 누적 (입력 순서 유지)
        Map<Long, Candidate> candidates = new LinkedHashMap<>();
        for (FilterProcedureRow row : rows) {
            BigDecimal strength = strengthByFilter.get(row.getFilterCode());
            if (strength == null || strength.signum() <= 0 || !conditionMatches(row, strength, budget)) {
                continue;
            }
            Candidate c = candidates.computeIfAbsent(row.getProcedureId(), id -> new Candidate(row));
            c.score = c.score.add(row.getWeight().multiply(strength));
            if (!c.reasonFilters.contains(row.getFilterCode())) {
                c.reasonFilters.add(row.getFilterCode());
            }
        }

        // 그룹 없는 시술은 각자 대표, 그룹 있는 시술은 그룹별로 모음
        List<RecommendedProcedure> result = new ArrayList<>();
        Map<String, List<Candidate>> groups = new LinkedHashMap<>();
        for (Candidate c : candidates.values()) {
            if (c.row.getPickGroup() == null) {
                result.add(c.toRecommended(List.of()));
            } else {
                groups.computeIfAbsent(c.row.getPickGroup(), g -> new ArrayList<>()).add(c);
            }
        }

        for (List<Candidate> group : groups.values()) {
            Candidate main = pickMain(group, budget);
            List<RecommendedProcedure.Alternative> alternatives = group.stream()
                    .filter(c -> c != main)
                    .sorted(Comparator.comparing((Candidate c) -> c.score).reversed()
                            .thenComparing(c -> c.row.getProcedureId()))
                    .map(c -> new RecommendedProcedure.Alternative(c.summary(), round(c.score)))
                    .toList();
            result.add(main.toRecommended(alternatives));
        }

        result.sort(Comparator.comparing(RecommendedProcedure::score).reversed()
                .thenComparing(r -> r.procedure().id()));
        return result;
    }

    static boolean conditionMatches(FilterProcedureRow row, BigDecimal strength, Budget budget) {
        String type = row.getCondType();
        if (type == null) {
            return true;
        }
        return switch (type) {
            case "STRENGTH_GTE" -> strength.compareTo(new BigDecimal(row.getCondValue())) >= 0;
            case "STRENGTH_LT" -> strength.compareTo(new BigDecimal(row.getCondValue())) < 0;
            case "BUDGET" -> budget.name().equals(row.getCondValue());
            default -> false; // 모르는 조건은 적용하지 않음
        };
    }

    // 그룹 안에서 대표 시술 고르기
    static Candidate pickMain(List<Candidate> group, Budget budget) {
        Comparator<Candidate> byScoreDesc = Comparator.comparing((Candidate c) -> c.score).reversed()
                .thenComparing(c -> c.row.getProcedureId());

        if (budget == Budget.EFFECT) {
            return group.stream().min(byScoreDesc).orElseThrow();
        }

        // 가성비: 최고 점수의 50% 이상 중 최저가 → 같으면 점수 높은 것
        BigDecimal max = group.stream().map(c -> c.score).max(Comparator.naturalOrder()).orElseThrow();
        BigDecimal threshold = max.multiply(VALUE_THRESHOLD);
        return group.stream()
                .filter(c -> c.score.compareTo(threshold) >= 0)
                .min(Comparator.comparing(Candidate::priceForCompare).thenComparing(byScoreDesc))
                .orElseThrow();
    }

    private static BigDecimal round(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    static final class Candidate {
        final FilterProcedureRow row;
        BigDecimal score = BigDecimal.ZERO;
        final List<String> reasonFilters = new ArrayList<>();

        Candidate(FilterProcedureRow row) {
            this.row = row;
        }

        int priceForCompare() {
            return row.getPriceMin() == null ? Integer.MAX_VALUE : row.getPriceMin();
        }

        ProcedureSummary summary() {
            return new ProcedureSummary(row.getProcedureId(), row.getProcedureName(), row.getCategory(),
                    row.getPickGroup(), row.getPriceMin(), row.getPriceMax());
        }

        RecommendedProcedure toRecommended(List<RecommendedProcedure.Alternative> alternatives) {
            return new RecommendedProcedure(summary(), round(score), List.copyOf(reasonFilters), alternatives);
        }
    }
}
