
package com.example.demo.controller;

import org.springframework.transaction.annotation.Transactional;
import com.example.demo.model.Post;
import com.example.demo.model.Like;
import com.example.demo.model.User;
import com.example.demo.model.SavedPost;

import com.example.demo.repository.PostRepository;
import com.example.demo.repository.LikeRepository;
import com.example.demo.repository.CommentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.SavedPostRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostRepository postRepository;
    private final LikeRepository likeRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final SavedPostRepository savedPostRepository;

    public PostController(
            PostRepository postRepository,
            LikeRepository likeRepository,
            CommentRepository commentRepository,
            UserRepository userRepository,
            SavedPostRepository savedPostRepository) {

        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.savedPostRepository = savedPostRepository;
    }

    // Get all posts
    @GetMapping
    public List<Post> getAllPosts() {

        List<Post> posts =
                postRepository.findAllByOrderByCreatedAtDesc();

        for (Post post : posts) {
            post.setLikes(
                    likeRepository.countByPostId(post.getId())
            );
        }

        return posts;
    }

    // Create a post using the logged-in user
    @PostMapping
    public ResponseEntity<?> createPost(
            @RequestBody Map<String, Object> request,
            Authentication authentication) {

        String content = (String) request.get("content");

        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Post content cannot be empty");
        }

        Optional<User> userOptional =
                userRepository.findByUsername(authentication.getName());

        if (userOptional.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not found");
        }

        Post post = new Post();
        post.setUser(userOptional.get());
        post.setContent(content);
        post.setCreatedAt(LocalDateTime.now());

        Post savedPost = postRepository.save(post);

        return ResponseEntity.status(HttpStatus.CREATED).body(savedPost);
    }

    // Save a post
    @PostMapping("/{postId}/save")
    public ResponseEntity<?> savePost(
            @PathVariable Long postId,
            Authentication authentication) {

        User user = userRepository
                .findByUsername(authentication.getName()).orElse(null);

        Post post = postRepository.findById(postId).orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        if (post == null) {
            return ResponseEntity.notFound().build();
        }

        if (savedPostRepository
                .findByUserIdAndPostId(user.getId(), postId).isEmpty()) {

            SavedPost saved = new SavedPost();
            saved.setUser(user);
            saved.setPost(post);
            savedPostRepository.save(saved);
        }

        return ResponseEntity.ok(Map.of("saved", true));
    }

    // Unsave a post
    @DeleteMapping("/{postId}/save")
    public ResponseEntity<?> unsavePost(
            @PathVariable Long postId,
            Authentication authentication) {

        User user = userRepository
                .findByUsername(authentication.getName()).orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        savedPostRepository
                .findByUserIdAndPostId(user.getId(), postId)
                .ifPresent(savedPostRepository::delete);

        return ResponseEntity.ok(Map.of("saved", false));
    }

    // LIKE / UNLIKE toggle
    @Transactional
    @PostMapping("/{postId}/like")
    public ResponseEntity<?> toggleLike(
            @PathVariable Long postId,
            Authentication authentication) {

        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        User user = userRepository
                .findByUsername(authentication.getName()).orElse(null);

        Post post = postRepository.findById(postId).orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("User not found");
        }

        if (post == null) {
            return ResponseEntity.notFound().build();
        }

        Optional<Like> existingLike =
                likeRepository.findByUserIdAndPostId(user.getId(), postId);

        if (existingLike.isPresent()) {

            likeRepository.delete(existingLike.get());

            return ResponseEntity.ok(
                    Map.of("liked", false, "message", "Post unliked")
            );
        }

        Like newLike = new Like();
        newLike.setUser(user);
        newLike.setPost(post);

        likeRepository.save(newLike);

        return ResponseEntity.ok(
                Map.of("liked", true, "message", "Post liked")
        );
    }

    // Get users who liked a post
    @GetMapping("/{postId}/likes")
    public ResponseEntity<?> getPostLikes(@PathVariable Long postId) {

        List<Like> likes = likeRepository.findByPostId(postId);

        List<Map<String, Object>> result = likes.stream().map(like -> {
            Map<String, Object> data = new HashMap<>();
            data.put("userId", like.getUser().getId());
            data.put("username", like.getUser().getUsername());
            return data;
        }).toList();

        return ResponseEntity.ok(result);
    }

    // Update a post
    @PutMapping("/{postId}")
    public ResponseEntity<?> updatePost(
            @PathVariable Long postId,
            @RequestBody Map<String, Object> request,
            Authentication authentication) {

        Optional<Post> postOptional =
                postRepository.findById(postId);

        if (postOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Post post = postOptional.get();

        if (!post.getUser().getUsername()
                .equals(authentication.getName())) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("You can only edit your own posts");
        }

        String content = (String) request.get("content");

        if (content == null || content.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Post content cannot be empty");
        }

        post.setContent(content);

        Post updatedPost = postRepository.save(post);

        return ResponseEntity.ok(updatedPost);
    }

    // Delete a post
    @Transactional
    @DeleteMapping("/{postId}")
    public ResponseEntity<?> deletePost(
            @PathVariable Long postId,
            Authentication authentication) {

        Optional<Post> postOptional =
                postRepository.findById(postId);

        if (postOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Post post = postOptional.get();

        if (!post.getUser().getUsername()
                .equals(authentication.getName())) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("You can only delete your own posts");
        }

        savedPostRepository.deleteByPostId(postId);
        likeRepository.deleteByPostId(postId);
        commentRepository.deleteByPostId(postId);
        postRepository.delete(post);

        return ResponseEntity.ok("Post deleted successfully");
    }
}
