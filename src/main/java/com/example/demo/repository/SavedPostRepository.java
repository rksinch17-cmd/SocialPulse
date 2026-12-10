package com.example.demo.repository;

import com.example.demo.model.SavedPost;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SavedPostRepository extends JpaRepository<SavedPost, Long> {
    List<SavedPost> findByUserIdOrderByIdDesc(Long userId);
    Optional<SavedPost> findByUserIdAndPostId(Long userId, Long postId);
    void deleteByUserId(Long userId);
    void deleteByPostId(Long postId);
}
