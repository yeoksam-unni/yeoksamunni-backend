package com.yeoksamunni.post.dao;

import com.yeoksamunni.post.dto.Comment;
import com.yeoksamunni.post.dto.Post;
import com.yeoksamunni.post.dto.PostBoard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PostDao {

    // board, procedureId가 null이면 전체. me: 로그인한 회원 (mine 표시용), onlyMine: 내 글만
    List<Post> selectPage(@Param("me") Long me, @Param("board") PostBoard board, @Param("procedureId") Long procedureId,
                          @Param("onlyMine") boolean onlyMine,
                          @Param("limit") int limit, @Param("offset") int offset);

    Post selectById(@Param("id") Long id, @Param("me") Long me);

    int insert(Post post);

    int update(Post post);

    int delete(@Param("id") Long id, @Param("memberId") Long memberId);

    List<Comment> selectComments(@Param("postId") Long postId, @Param("me") Long me);

    int insertComment(Comment comment);

    int deleteComment(@Param("id") Long id, @Param("postId") Long postId, @Param("memberId") Long memberId);
}
