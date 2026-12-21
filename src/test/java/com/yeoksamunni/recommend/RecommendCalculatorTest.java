package com.yeoksamunni.recommend;

import com.yeoksamunni.catalog.dto.FilterProcedureRow;
import com.yeoksamunni.recommend.dto.Budget;
import com.yeoksamunni.recommend.dto.EditItem;
import com.yeoksamunni.recommend.dto.RecommendedProcedure;
import com.yeoksamunni.recommend.service.RecommendCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 노션 매핑표 규칙 그대로 계산되는지 (DB 없이)
class RecommendCalculatorTest {

    private static FilterProcedureRow row(String filter, long procId, String procName, String group,
                                          String weight, String condType, String condValue, int priceMin) {
        FilterProcedureRow r = new FilterProcedureRow();
        r.setFilterCode(filter);
        r.setProcedureId(procId);
        r.setProcedureName(procName);
        r.setCategory("리프팅");
        r.setPickGroup(group);
        r.setWeight(new BigDecimal(weight));
        r.setCondType(condType);
        r.setCondValue(condValue);
        r.setPriceMin(priceMin);
        r.setPriceMax(priceMin * 2);
        return r;
    }

    // F1 턱선 리프팅 + F2 하관 슬림 (매핑표 그대로)
    private static List<FilterProcedureRow> jawRows() {
        return List.of(
                row("F1_jaw_lift", 1, "울쎄라", "리프팅 장비", "1.0", "STRENGTH_GTE", "3", 80),
                row("F1_jaw_lift", 1, "울쎄라", "리프팅 장비", "0.5", "STRENGTH_LT", "3", 80),
                row("F1_jaw_lift", 2, "슈링크", "리프팅 장비", "1.0", "STRENGTH_LT", "3", 9),
                row("F1_jaw_lift", 2, "슈링크", "리프팅 장비", "0.5", "STRENGTH_GTE", "3", 9),
                row("F1_jaw_lift", 3, "온다리프팅", "리프팅 장비", "0.6", null, null, 21),
                row("F2_lower_slim", 4, "인모드", "리프팅 장비", "1.0", null, null, 60),
                row("F2_lower_slim", 3, "온다리프팅", "리프팅 장비", "1.0", null, null, 21),
                row("F2_lower_slim", 30, "얼굴 윤곽 조각주사", null, "0.6", "BUDGET", "VALUE", 12),
                row("F2_lower_slim", 30, "얼굴 윤곽 조각주사", null, "0.3", "BUDGET", "EFFECT", 12)
        );
    }

    private static EditItem edit(String code, String strength) {
        return new EditItem(code, new BigDecimal(strength));
    }

    @Test
    void 강도_3_이상이면_울쎄라가_대표_슈링크는_대안() {
        List<RecommendedProcedure> result = RecommendCalculator.calculate(
                List.of(edit("F1_jaw_lift", "4")), Budget.EFFECT, jawRows());

        // 울쎄라 1.0*4=4, 온다 0.6*4=2.4, 슈링크 0.5*4=2 → 같은 그룹이라 울쎄라만 대표
        assertThat(result).hasSize(1);
        RecommendedProcedure main = result.get(0);
        assertThat(main.procedure().name()).isEqualTo("울쎄라");
        assertThat(main.score()).isEqualByComparingTo("4.00");
        assertThat(main.alternatives()).extracting(a -> a.procedure().name())
                .containsExactly("온다리프팅", "슈링크");
        assertThat(main.reasonFilters()).containsExactly("F1_jaw_lift");
    }

    @Test
    void 강도_3_미만이면_슈링크가_대표() {
        List<RecommendedProcedure> result = RecommendCalculator.calculate(
                List.of(edit("F1_jaw_lift", "2")), Budget.EFFECT, jawRows());

        assertThat(result.get(0).procedure().name()).isEqualTo("슈링크");
    }

    @Test
    void 여러_필터에_걸린_시술은_점수를_합산한다() {
        // 강도 2: 슈링크 2.0, 울쎄라 1.0, 온다 0.6*2 + 1.0*2 = 3.2, 인모드 2.0
        List<RecommendedProcedure> result = RecommendCalculator.calculate(
                List.of(edit("F1_jaw_lift", "2"), edit("F2_lower_slim", "2")), Budget.EFFECT, jawRows());

        RecommendedProcedure lifting = result.stream()
                .filter(r -> "리프팅 장비".equals(r.procedure().pickGroup())).findFirst().orElseThrow();
        assertThat(lifting.procedure().name()).isEqualTo("온다리프팅");
        assertThat(lifting.score()).isEqualByComparingTo("3.20");
        assertThat(lifting.reasonFilters()).containsExactly("F1_jaw_lift", "F2_lower_slim");
    }

    @Test
    void 가성비면_최고점의_절반_이상_중_가장_싼_시술이_대표() {
        // 강도 4: 울쎄라 4.0(80만), 온다 2.4(21만), 슈링크 2.0(9만) → 기준 2.0 이상 중 최저가 = 슈링크
        List<RecommendedProcedure> result = RecommendCalculator.calculate(
                List.of(edit("F1_jaw_lift", "4")), Budget.VALUE, jawRows());

        assertThat(result.get(0).procedure().name()).isEqualTo("슈링크");
        assertThat(result.get(0).alternatives()).extracting(a -> a.procedure().name())
                .containsExactly("울쎄라", "온다리프팅");
    }

    @Test
    void 예산_조건은_선택한_예산의_가중치만_적용() {
        List<RecommendedProcedure> value = RecommendCalculator.calculate(
                List.of(edit("F2_lower_slim", "5")), Budget.VALUE, jawRows());
        List<RecommendedProcedure> effect = RecommendCalculator.calculate(
                List.of(edit("F2_lower_slim", "5")), Budget.EFFECT, jawRows());

        assertThat(score(value, "얼굴 윤곽 조각주사")).isEqualByComparingTo("3.00");   // 0.6*5
        assertThat(score(effect, "얼굴 윤곽 조각주사")).isEqualByComparingTo("1.50");  // 0.3*5
    }

    @Test
    void 강도_0인_편집은_무시한다() {
        List<RecommendedProcedure> result = RecommendCalculator.calculate(
                List.of(edit("F1_jaw_lift", "0")), Budget.EFFECT, jawRows());

        assertThat(result).isEmpty();
    }

    @Test
    void 결과는_점수_높은_순() {
        List<RecommendedProcedure> result = RecommendCalculator.calculate(
                List.of(edit("F1_jaw_lift", "1"), edit("F2_lower_slim", "5")), Budget.VALUE, jawRows());

        assertThat(result).extracting(RecommendedProcedure::score)
                .isSortedAccordingTo((a, b) -> b.compareTo(a));
    }

    private static BigDecimal score(List<RecommendedProcedure> result, String name) {
        return result.stream().filter(r -> r.procedure().name().equals(name))
                .findFirst().orElseThrow().score();
    }
}
