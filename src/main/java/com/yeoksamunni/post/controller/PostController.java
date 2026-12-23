package com.yeoksamunni.post.controller;

import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import com.yeoksamunni.post.dto.CommentRequest;
import com.yeoksamunni.post.dto.PostBoard;
import com.yeoksamunni.post.dto.PostDetail;
import com.yeoksamunni.post.dto.PostPage;
import com.yeoksamunni.post.dto.PostRequest;
import com.yeoksamunni.post.service.PostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// 수다방과 발표 질문함 (전부 로그인 필요. 수정·삭제는 글쓴이만. 게스트는 질문함에만 쓸 수 있음)
@RestController
@RequestMapping("/api/posts")
@RequiredArgsConstructor
public class PostController {

    private final PostService postService;

    // ?procedureId=1 → 그 시술 글만, ?mine=true → 내 글만 (수다방과 질문함 모두), ?board=QUESTION → 질문함
    @GetMapping
    public PostPage list(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @RequestParam(required = false) PostBoard board,
            @RequestParam(required = false) Long procedureId,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "0") int page) {
        return postService.getPosts(loginMember.getId(), board, procedureId, mine, page);
    }

    // 글 + 댓글
    @GetMapping("/{id}")
    public PostDetail detail(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long id) {
        return postService.getPost(loginMember.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PostDetail create(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @Valid @RequestBody PostRequest request) {
        return postService.create(loginMember.getId(), loginMember.isGuest(), request);
    }

    @PutMapping("/{id}")
    public PostDetail update(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long id,
            @Valid @RequestBody PostRequest request) {
        return postService.update(loginMember.getId(), loginMember.isGuest(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long id) {
        postService.delete(loginMember.getId(), id);
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public PostDetail addComment(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long id,
            @Valid @RequestBody CommentRequest request) {
        return postService.addComment(loginMember.getId(), id, request.content());
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @PathVariable Long id,
            @PathVariable Long commentId) {
        postService.deleteComment(loginMember.getId(), id, commentId);
    }
}
