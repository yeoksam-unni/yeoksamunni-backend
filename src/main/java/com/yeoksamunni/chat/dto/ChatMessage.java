package com.yeoksamunni.chat.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// chat_message 테이블 한 줄 (질문 하나와 답변 하나)
@Getter
@Setter
@NoArgsConstructor
public class ChatMessage {
    private Long id;
    private Long reportId;
    private String requestKey;      // 화면이 보낸 요청 키 (없으면 null)
    private String question;
    private String answer;
    private String status;
    private String procedureIds;    // 쉼표 구분
    private String sources;         // 한 줄에 하나씩 "이름<탭>주소"
    private LocalDateTime createdAt;
}
