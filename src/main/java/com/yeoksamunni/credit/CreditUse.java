package com.yeoksamunni.credit;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// credit_use 테이블 한 줄 (AI 호출 한 건)
@Getter
@Setter
@NoArgsConstructor
public class CreditUse {
    private Long id;
    private Long memberId;
    private CreditFeature feature;
    private String requestKey;
    private String status;      // PROCESSING, DONE, REFUNDED
    private int cost;
    private String reason;
    private int attempt;        // 환불받고 같은 키로 다시 하면 +1
    private boolean stuck;      // PROCESSING인 채로 4분이 지남 (조회할 때 계산)

    // 원장의 ref_id. 시도마다 달라서 USE와 REFUND가 시도마다 한 줄씩만 생김
    String ref() {
        return "use:" + id + ":" + attempt;
    }
}
