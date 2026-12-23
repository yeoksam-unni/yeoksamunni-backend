package com.yeoksamunni.report.send;

// 리포트 링크를 보내는 방법. 알림톡을 붙일 때는 AlimtalkSender를 새로 만들면 됨
public interface ReportSender {

    // report_send.channel에 남길 이름
    String channel();

    // 설정이 없으면 false
    boolean available();

    // 보낸 계정 이름을 돌려줌. 실패하면 RuntimeException. link에는 토큰이 들어 있으니 로그에 남기지 말 것
    String send(String to, String link);
}
