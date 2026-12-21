package com.yeoksamunni.catalog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// edit_filter 한 줄 + 속한 부위 코드 (MyBatis 결과용)
@Getter
@Setter
@NoArgsConstructor
public class FilterRow {
    private String code;
    private String name;
    private String engine;   // SHAPE / SHADING / SKIN
    private boolean brush;   // 브러시로 칠하는 필터인지
    private String regionCode;
}
