
package com.example.demo.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.PostRepository;
import com.example.demo.repository.LikeRepository;
import com.example.demo.repository.CommentRepository;
import com.example.demo.repository.SavedPostRepository;
import com.example.demo.model.Post;
import org.springframework.transaction.annotation.Transactional;
import com.example.demo.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final PostRepository postRepository;
    private final LikeRepository likeRepository;
    private final CommentRepository commentRepository;
    private final SavedPostRepository savedPostRepository;
    private final JdbcTemplate jdbcTemplate;

    public UserController(
            UserService userService,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            PostRepository postRepository,
            LikeRepository likeRepository,
            CommentRepository commentRepository,
            SavedPostRepository savedPostRepository,
            JdbcTemplate jdbcTemplate) {

        this.userService = userService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.postRepository = postRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.savedPostRepository = savedPostRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    // USER REGISTRATION
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody User user) {
        try {
            User savedUser = userService.registerUser(user);

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(savedUser);

        } catch (IllegalArgumentException ex) {
            return ResponseEntity
                    .badRequest()
                    .body(ex.getMessage());
        }
    }

    // USER LOGIN
    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody Map<String, String> credentials,
            HttpServletRequest request,
            HttpServletResponse response) {

        String username = credentials.get("username");
        String password = credentials.get("password");

        if (username == null || password == null
                || username.isBlank() || password.isBlank()) {

            return ResponseEntity
                    .badRequest()
                    .body("Username and password are required");
        }

        User user = userService.findByUsername(username)
                .orElse(null);

        if (user == null) {
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid username or password");
        }

        // Upgrade older plaintext passwords to BCrypt if necessary.
        String storedPassword = user.getPassword();

        if (!storedPassword.startsWith("$2")) {

            if (!storedPassword.equals(password)) {
                return ResponseEntity
                        .status(HttpStatus.UNAUTHORIZED)
                        .body("Invalid username or password");
            }

            user.setPassword(passwordEncoder.encode(password));
            userRepository.save(user);
        }

        try {
            Authentication authentication =
                    authenticationManager.authenticate(
                            new UsernamePasswordAuthenticationToken(
                                    username,
                                    password
                            )
                    );

            SecurityContext context =
                    SecurityContextHolder.createEmptyContext();

            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);

            request.getSession(true);

            securityContextRepository.saveContext(
                    context,
                    request,
                    response
            );

            return ResponseEntity.ok(user);

        } catch (AuthenticationException ex) {

            SecurityContextHolder.clearContext();

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body("Invalid username or password");
        }
    }

    // GET CURRENTLY LOGGED-IN USER
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        return userService.findByUsername(authentication.getName())
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() ->
                        ResponseEntity.notFound().build());
    }

    // UPDATE LOGGED-IN USER PROFILE
    @PutMapping("/me")
    public ResponseEntity<?> updateMyProfile(
            @RequestBody Map<String, String> payload,
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response) {

        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        User user = userRepository.findByUsername(authentication.getName())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        String username = payload.getOrDefault("username", "").trim();
        String bio = payload.getOrDefault("bio", "").trim();

        if (username.isBlank()) {
            return ResponseEntity.badRequest()
                    .body("Username cannot be empty");
        }

        if (username.length() > 50 || bio.length() > 300) {
            return ResponseEntity.badRequest()
                    .body("Username must be 50 characters or less and bio 300 characters or less");
        }

        if (!username.equals(user.getUsername())
                && userRepository.existsByUsername(username)) {
            return ResponseEntity.badRequest()
                    .body("Username is already taken");
        }

        user.setUsername(username);
        user.setBio(bio);

        User updated = userRepository.save(user);

        if (!username.equals(authentication.getName())) {

            Authentication updatedAuthentication =
                    new UsernamePasswordAuthenticationToken(
                            username,
                            null,
                            authentication.getAuthorities());

            SecurityContext context =
                    SecurityContextHolder.createEmptyContext();

            context.setAuthentication(updatedAuthentication);
            SecurityContextHolder.setContext(context);

            securityContextRepository.saveContext(
                    context,
                    request,
                    response);
        }

        return ResponseEntity.ok(updated);
    }

    // GET SAVED POSTS
    @GetMapping("/me/saved-posts")
    public ResponseEntity<?> getMySavedPosts(
            Authentication authentication) {

        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User user = userRepository.findByUsername(authentication.getName())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        List<Post> posts =
                savedPostRepository.findByUserIdOrderByIdDesc(user.getId())
                        .stream()
                        .map(saved -> saved.getPost())
                        .toList();

        return ResponseEntity.ok(posts);
    }

    // DELETE LOGGED-IN ACCOUNT
    @Transactional
    @DeleteMapping("/me")
    public ResponseEntity<?> deleteMyAccount(
            @RequestBody Map<String, String> payload,
            Authentication authentication,
            HttpServletRequest request) {

        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        User user = userRepository.findByUsername(authentication.getName())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Please log in");
        }

        String password = payload.get("password");

        if (password == null
                || !passwordEncoder.matches(password, user.getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body("Incorrect password");
        }

        Long userId = user.getId();

        // Delete follow relationships involving this user.
        jdbcTemplate.update(
                "DELETE FROM user_follows WHERE follower_id = ? OR following_id = ?",
                userId,
                userId
        );

        // Find all posts owned by this user.
        List<Post> ownedPosts =
                postRepository.findByUserIdOrderByCreatedAtDesc(userId);

        // Delete data connected to those posts.
        for (Post post : ownedPosts) {
            savedPostRepository.deleteByPostId(post.getId());
            likeRepository.deleteByPostId(post.getId());
            commentRepository.deleteByPostId(post.getId());
        }

        // Delete interactions created by this user.
        commentRepository.deleteByUserId(userId);
        likeRepository.deleteByUserId(userId);
        savedPostRepository.deleteByUserId(userId);

        // Delete the user's posts.
        postRepository.deleteAll(ownedPosts);

        // Delete the user account.
        userRepository.delete(user);

        // Clear login session.
        SecurityContextHolder.clearContext();

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.ok("Account deleted successfully");
    }

    // USER LOGOUT
    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            HttpServletRequest request) {

        SecurityContextHolder.clearContext();

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.ok("Logged out successfully");
    }

    // GET USER BY ID
    @GetMapping("/{id}")
    public ResponseEntity<?> getUserById(
            @PathVariable Long id) {

        return userService.findById(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() ->
                        ResponseEntity.notFound().build());
    }
}
