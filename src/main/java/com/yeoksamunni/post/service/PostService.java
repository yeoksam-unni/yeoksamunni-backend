package com.yeoksamunni.post.service;

import com.yeoksamunni.catalog.dao.CatalogDao;
import com.yeoksamunni.common.exception.BadRequestException;
import com.yeoksamunni.common.exception.NotFoundException;
import com.yeoksamunni.post.dao.PostDao;
import com.yeoksamunni.post.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PostService {

    private static final int PAGE_SIZE = 20;

    private final PostDao postDao;
    private final CatalogDao catalogDao;

    // page는 0부터. 한 개 더 가져와서 다음 페이지가 있는지 확인
    public PostPage getPosts(Long memberId, Long procedureId, boolean onlyMine, int page) {
        List<Post> posts = postDao.selectPage(memberId, procedureId, onlyMine, PAGE_SIZE + 1, Math.max(page, 0) * PAGE_SIZE);
        boolean hasNext = posts.size() > PAGE_SIZE;
        return new PostPage(hasNext ? posts.subList(0, PAGE_SIZE) : posts, hasNext);
    }

    public PostDetail getPost(Long memberId, Long id) {
        Post post = postDao.selectById(id, memberId);
        if (post == null) {
            throw new NotFoundException("글을 찾을 수 없습니다");
        }
        return new PostDetail(post, postDao.selectComments(id, memberId));
    }

    public PostDetail create(Long memberId, PostRequest request) {
        Post post = toPost(null, memberId, request);
        postDao.insert(post);
        return getPost(memberId, post.getId());
    }

    public PostDetail update(Long memberId, Long id, PostRequest request) {
        if (!getPost(memberId, id).post().isMine()) {
            throw new NotFoundException("글을 찾을 수 없습니다");
        }
        postDao.update(toPost(id, memberId, request));
        return getPost(memberId, id);
    }

    public void delete(Long memberId, Long id) {
        if (postDao.delete(id, memberId) == 0) {
            throw new NotFoundException("글을 찾을 수 없습니다");
        }
    }

    public PostDetail addComment(Long memberId, Long postId, String content) {
        getPost(memberId, postId);      // 없는 글이면 404
        Comment comment = new Comment();
        comment.setPostId(postId);
        comment.setMemberId(memberId);
        comment.setContent(content.strip());
        postDao.insertComment(comment);
        return getPost(memberId, postId);
    }

    public void deleteComment(Long memberId, Long postId, Long commentId) {
        if (postDao.deleteComment(commentId, postId, memberId) == 0) {
            throw new NotFoundException("댓글을 찾을 수 없습니다");
        }
    }

    private Post toPost(Long id, Long memberId, PostRequest request) {
        if (request.procedureId() != null && catalogDao.selectProcedure(request.procedureId()) == null) {
            throw new BadRequestException("없는 시술입니다: " + request.procedureId());
        }
        Post post = new Post();
        post.setId(id);
        post.setMemberId(memberId);
        post.setProcedureId(request.procedureId());
        post.setTitle(request.title().strip());
        post.setContent(request.content().strip());
        return post;
    }
}
