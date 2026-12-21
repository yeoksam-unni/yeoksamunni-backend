package com.yeoksamunni.recommend.dto;

// 예산 선호. 같은 그룹(예: 리프팅 장비) 안에서 대표 시술을 고르는 기준
public enum Budget {
    VALUE,   // 가성비: 그룹 최고 점수의 50% 이상인 시술 중 가장 저렴한 것
    EFFECT   // 효과 위주: 그룹 안에서 점수가 가장 높은 것
}
