package com.example.productcataloglab.posts;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;

    @Transactional
    public PostResponse createPost(PostRequest request) {
        String author = request.author().trim();
        String title = request.title().trim();
        String content = request.content().trim();

        if (title.length() < 5) {
            throw new IllegalArgumentException("Title must be at least 5 characters after trimming.");
        }
        if (postRepository.existsByTitleIgnoreCase(title)) {
            throw new PostAlreadyExistsException("A post with this title already exists.");
        }

        Post post = Post.builder()
                .author(author)
                .topic(request.topic())
                .title(title)
                .content(content)
                .build();

        try {
            Post saved = postRepository.saveAndFlush(post);
            log.info("Created post ID={} by: {}", saved.getId(), sanitizeForLog(author));
            return PostMapper.toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new PostAlreadyExistsException("A post with this title already exists.");
        }
    }

    @Transactional
    public PostResponse updatePost(Long id, PostUpdateRequest request) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new PostNotFoundException(id));

        String title = request.title().trim();
        String content = request.content().trim();

        if (title.length() < 5) {
            throw new IllegalArgumentException("Title must be at least 5 characters after trimming.");
        }
        if (postRepository.existsByTitleIgnoreCaseAndIdNot(title, id)) {
            throw new PostAlreadyExistsException("A post with this title already exists.");
        }

        post.setTopic(request.topic());
        post.setTitle(title);
        post.setContent(content);

        try {
            Post updated = postRepository.saveAndFlush(post);
            log.info("Updated post ID={}", id);
            return PostMapper.toResponse(updated);
        } catch (DataIntegrityViolationException ex) {
            throw new PostAlreadyExistsException("A post with this title already exists.");
        }
    }

    public List<PostResponse> getAllPosts() {
        return postRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(PostMapper::toResponse)
                .toList();
    }

    public PostResponse getPostById(Long id) {
        return postRepository.findById(id)
                .map(PostMapper::toResponse)
                .orElseThrow(() -> new PostNotFoundException(id));
    }

    @Transactional
    public void deletePost(Long id) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new PostNotFoundException(id));
        postRepository.delete(post);
        log.info("Deleted post ID={}", id);
    }

    public List<PostResponse> getPostsByTopic(PostTopic topic) {
        return postRepository.findByTopic(topic)
                .stream()
                .map(PostMapper::toResponse)
                .toList();
    }

    public List<PostResponse> searchByTitle(String title) {
        String trimmed = title.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Search phrase must not be empty.");
        }
        return postRepository.findByTitleContainingIgnoreCase(trimmed)
                .stream()
                .map(PostMapper::toResponse)
                .toList();
    }

    private String sanitizeForLog(String value) {
        return value.replaceAll("[\\r\\n\\t]", "_");
    }
}