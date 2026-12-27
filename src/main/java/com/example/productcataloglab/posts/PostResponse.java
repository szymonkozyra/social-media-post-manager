package com.example.productcataloglab.posts;

import java.time.LocalDateTime;

public record PostResponse(
        Long id,
        String author,
        PostTopic topic,
        String title,
        String content,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}