package com.yeoksamunni.chat.dto;

import java.util.List;

// status: ok / urgent(응급) / consult(병원 확인) / clarify(다시 질문) / insufficient(자료 없음) / price_db(가격)
public record ChatResponse(Long id, String question, String answer, String status, List<Source> sources) {

    public record Source(String name, String url) {
    }

    public static ChatResponse from(ChatMessage m) {
        List<Source> sources = m.getSources() == null || m.getSources().isEmpty() ? List.of()
                : m.getSources().lines()
                        .map(line -> line.split("\t", 2))
                        .map(part -> new Source(part[0], part[1]))
                        .toList();
        return new ChatResponse(m.getId(), m.getQuestion(), m.getAnswer(), m.getStatus(), sources);
    }
}
