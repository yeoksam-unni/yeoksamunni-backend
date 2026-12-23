package com.yeoksamunni.report.send;

import com.yeoksamunni.mail.MailGateway;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 메일에는 링크만 넣음. 이름, 시술 내용, 얼굴 사진은 넣지 않음
@Component
@RequiredArgsConstructor
public class EmailReportSender implements ReportSender {

    private static final String SUBJECT = "[역삼언니] 상담 리포트가 준비됐어요";
    private static final String TEXT = """
            상담 리포트가 준비됐어요.
            아래 링크는 24시간 동안 열려요.

            %s

            링크가 있으면 누구나 볼 수 있으니 다른 사람에게 전달하지 마세요.
            직접 요청하지 않았다면 이 메일을 무시하세요.
            """;
    private static final String HTML = """
            <div style="max-width:480px;margin:0 auto;padding:32px 20px;font-family:sans-serif;color:#1C1F21;line-height:1.6">
              <p style="margin:0;color:#C2255C;font-weight:700">역삼언니</p>
              <h1 style="margin:12px 0;font-size:22px">상담 리포트가 준비됐어요</h1>
              <p>아래 버튼은 24시간 동안 열려요.</p>
              <p style="margin:24px 0"><a href="%s" style="display:inline-block;padding:14px 28px;border-radius:12px;background:#C2255C;color:#ffffff;font-weight:700;text-decoration:none">리포트 보기</a></p>
              <p style="font-size:13px;color:#5F676C">링크가 있으면 누구나 볼 수 있으니 다른 사람에게 전달하지 마세요.<br>직접 요청하지 않았다면 이 메일을 무시하세요.</p>
            </div>
            """;

    private final MailGateway mail;

    @Override
    public String channel() {
        return "EMAIL";
    }

    @Override
    public boolean available() {
        return mail.available();
    }

    @Override
    public String send(String to, String link) {
        return mail.send(to, SUBJECT, TEXT.formatted(link), HTML.formatted(link)).name();
    }
}
