package com.yeoksamunni.chat.controller;

import com.yeoksamunni.chat.dto.ChatRequest;
import com.yeoksamunni.chat.dto.ChatResponse;
import com.yeoksamunni.chat.service.ChatService;
import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.report.dto.ReportQuestion;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 리포트 챗봇 (전부 로그인 필요, 본인 리포트만)
@RestController
@RequestMapping("/api/reports/{reportId}")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    // 지난 대화 (오래된 것부터)
    @GetMapping("/chat")
    public List<ChatResponse> messages(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId) {
        return chatService.getMessages(loginMember.getId(), reportId);
    }

    // 질문하기 (크레딧 차감). 같은 Idempotency-Key로 다시 오면 저장된 답을 돌려줌
    @PostMapping("/chat")
    public ChatResponse ask(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId,
            @RequestHeader(value = "Idempotency-Key", required = false) String requestKey,
            @Valid @RequestBody ChatRequest request) {
        return chatService.ask(loginMember.getId(), reportId, requestKey, request.question());
    }

    // 피부과에서 물어볼 질문 만들기 (최종 리포트를 받기 직전에 호출)
    @PostMapping("/questions")
    public List<ReportQuestion> makeQuestions(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long reportId) {
        return chatService.makeQuestions(loginMember.getId(), reportId);
    }
}
