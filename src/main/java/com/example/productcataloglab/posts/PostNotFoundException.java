package com.example.productcataloglab.posts;

public class PostNotFoundException extends RuntimeException {
    public PostNotFoundException(Long id) {
        super("Post with ID " + id + " does not exist");
    }
}