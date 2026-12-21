package com.yeoksamunni.catalog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PriceRow {
    private String optionName;
    private String products;
    private String basis;
    private Integer totalMin;
    private Integer totalMax;
}
