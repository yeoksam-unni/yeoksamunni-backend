package com.yeoksamunni.credit;

import java.util.Map;

public record CreditResponse(int balance, Map<CreditFeature, Integer> costs) {
}
