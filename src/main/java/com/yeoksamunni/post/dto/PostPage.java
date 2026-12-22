package com.yeoksamunni.post.dto;

import java.util.List;

public record PostPage(List<Post> posts, boolean hasNext) {
}
