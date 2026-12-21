package com.yeoksamunni.catalog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// procedure_info 한 줄 + 가격 범위 (옵션 중 최저가 ~ 최고가, 만원)
@Getter
@Setter
@NoArgsConstructor
public class ProcedureRow {
    private Long id;
    private String name;
    private String category;
    private String pickGroup;
    private String effect;
    private String durationText;
    private String sessionsText;
    private String downtimeText;
    private Integer priceMin;
    private Integer priceMax;
}
