package com.yeoksamunni.payment;

import jakarta.validation.constraints.NotBlank;

public record OrderRequest(@NotBlank(message = "상품을 골라주세요") String productCode) {
}
