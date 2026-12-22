package com.yeoksamunni.post.dto;

import java.util.List;

public record PostDetail(Post post, List<Comment> comments) {
}
