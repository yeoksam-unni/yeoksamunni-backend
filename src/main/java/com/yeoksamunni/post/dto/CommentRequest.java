package com.yeoksamunni.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentRequest(
        @NotBlank(message = "댓글을 입력해주세요")
        @Size(max = 500, message = "댓글은 500자 이하로 입력해주세요")
        String content
) {
}
