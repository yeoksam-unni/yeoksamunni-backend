package com.yeoksamunni.post.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 글쓰기·수정. procedureId가 null이면 자유 수다. board가 null이면 수다방이고, 수정할 때는 쓰지 않음
public record PostRequest(
        PostBoard board,
        Long procedureId,
        @NotBlank(message = "제목을 입력해주세요")
        @Size(max = 100, message = "제목은 100자 이하로 입력해주세요")
        String title,
        @NotBlank(message = "내용을 입력해주세요")
        @Size(max = 3000, message = "내용은 3000자 이하로 입력해주세요")
        String content
) {
}
