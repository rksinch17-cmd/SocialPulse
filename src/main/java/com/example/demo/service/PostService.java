package com.example.demo.service;

import com.example.demo.model.Like;
import com.example.demo.model.Post;
import com.example.demo.model.User;
import com.example.demo.repository.LikeRepository;
import com.example.demo.repository.PostRepository;
import com.example.demo.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class PostService {

    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final LikeRepository likeRepository;

    public PostService(
        PostRepository postRepository,
        UserRepository userRepository,
        LikeRepository likeRepository
    ) {
        this.postRepository = postRepository;
        this.userRepository = userRepository;
        this.likeRepository = likeRepository;
    }

    public Post createPost(Long userId, String content) {
        User user = userRepository
            .findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Post post = new Post();
        post.setUser(user);
        post.setContent(content);
        post.setCreatedAt(LocalDateTime.now());
        post.setLikes(0L);
        return postRepository.save(post);
    }

    public List<Post> getAllPosts() {
        List<Post> posts = postRepository.findAllByOrderByCreatedAtDesc();
        for (Post post : posts) {
            post.setLikes(likeRepository.countByPostId(post.getId()));
        }
        return posts;
    }

    public long toggleLike(Long userId, Long postId) {
        User user = userRepository
            .findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Post post = postRepository
            .findById(postId)
            .orElseThrow(() -> new IllegalArgumentException("Post not found"));

        likeRepository
            .findByUserIdAndPostId(userId, postId)
            .ifPresentOrElse(
                likeRepository::delete,
                () -> {
                    Like newLike = new Like();
                    newLike.setUser(user);
                    newLike.setPost(post);
                    likeRepository.save(newLike);
                }
            );

        return likeRepository.countByPostId(postId);
    }
}