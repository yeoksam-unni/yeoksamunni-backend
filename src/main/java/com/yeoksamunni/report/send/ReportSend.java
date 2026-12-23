package com.yeoksamunni.report.send;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// report_send 한 줄
@Getter
@Setter
@NoArgsConstructor
public class ReportSend {
    private Long id;
    private Long memberId;
    private Long reportId;
    private String requestKey;
    private String channel;
    private String recipient;   // 가린 주소
    private String status;      // PENDING / SENT / FAILED
    private String tokenHash;
}
