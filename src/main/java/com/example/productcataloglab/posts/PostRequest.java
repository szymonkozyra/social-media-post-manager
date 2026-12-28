package com.example.productcataloglab.posts;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@JsonPropertyOrder({"author", "topic", "title", "content"})
public record PostRequest(
        @NotBlank(message = "Author is required")
        @Size(max = 255, message = "Author must be at most 255 characters")
        String author,

        @NotNull(message = "Topic is required")
        PostTopic topic,

        @NotBlank(message = "Title is required")
        @Size(min = 5, max = 100, message = "Title must be between 5 and 100 characters")
        String title,

        @NotBlank(message = "Content must not be empty")
        @Size(max = 1000, message = "Content must be at most 1000 characters")
        String content
) {
}