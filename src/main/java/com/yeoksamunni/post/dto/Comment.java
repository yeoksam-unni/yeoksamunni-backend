package com.yeoksamunni.post.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// post_comment 테이블 한 줄 + 글쓴이 닉네임
@Getter
@Setter
@NoArgsConstructor
public class Comment {
    private Long id;
    @JsonIgnore
    private Long postId;
    @JsonIgnore
    private Long memberId;
    private String content;
    private String nickname;
    private boolean mine;
    private LocalDateTime createdAt;
}
