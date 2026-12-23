package com.yeoksamunni.post.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// post 테이블 한 줄 + 글쓴이 닉네임, 시술 이름, 댓글 수
@Getter
@Setter
@NoArgsConstructor
public class Post {
    private Long id;
    @JsonIgnore
    private Long memberId;
    private PostBoard board;
    private Long procedureId;
    private String title;
    private String content;
    private String nickname;
    private String procedureName;
    private int commentCount;
    private boolean mine;       // 내가 쓴 글인지 (수정·삭제 버튼 표시용)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
