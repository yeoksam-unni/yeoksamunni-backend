package com.yeoksamunni.auth.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class EmailVerification {
    private Long id;
    private String email;
    private EmailPurpose purpose;
    private String codeHash;
    private int attempts;
    private boolean expired;
}
