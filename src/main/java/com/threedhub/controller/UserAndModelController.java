package com.threedhub.controller;

import com.threedhub.entity.Model3D;
import com.threedhub.entity.User;
import com.threedhub.service.CloudinaryService;
import com.threedhub.service.StorePersistenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserAndModelController {

    private final StorePersistenceService persistenceService;
    private final PasswordEncoder passwordEncoder;
    private final CloudinaryService cloudinaryService;

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam(value = "iconFile", required = false) MultipartFile iconFile
    ) {
        try {
            if (persistenceService.userExistsByEmail(email)) {
                return ResponseEntity.badRequest().body(Map.of("error", "A user with this email already exists!"));
            }

            String cloudIconUrl = null;
            if (iconFile != null && !iconFile.isEmpty()) {
                cloudIconUrl = cloudinaryService.uploadFile(iconFile, "icons", "image");
            }

            User user = User.builder()
                    .name(name)
                    .email(email)
                    .icon(cloudIconUrl)
                    .password(passwordEncoder.encode(password))
                    .build();

            persistenceService.saveUser(user);
            return ResponseEntity.ok(Map.of(
                    "userId", user.getId(),
                    "name", user.getName(),
                    "email", user.getEmail(),
                    "icon", user.getIcon() != null ? user.getIcon() : ""
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Server error during registration"));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        try {
            String email = body.get("email");
            String password = body.get("password");

            User user = persistenceService.findUserByEmail(email);
            if (user == null) {
                return ResponseEntity.status(404).body(Map.of("error", "User does not exist!"));
            }
            if (!passwordEncoder.matches(password, user.getPassword())) {
                return ResponseEntity.badRequest().body(Map.of("error", "Incorrect password!"));
            }

            return ResponseEntity.ok(Map.of(
                    "userId", user.getId(),
                    "name", user.getName(),
                    "email", user.getEmail(),
                    "icon", user.getIcon() != null ? user.getIcon() : ""
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Server error while logging in"));
        }
    }

    @GetMapping("/models")
    public ResponseEntity<List<Model3D>> getModels(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long userId
    ) {
        return ResponseEntity.ok(persistenceService.findModels(search, userId));
    }

    @GetMapping("/users")
    public ResponseEntity<List<User>> getUsers(@RequestParam(required = false) String search) {
        return ResponseEntity.ok(persistenceService.findUsers(search));
    }

    @GetMapping({"/users/{id}", "/user/{id}"})
    public ResponseEntity<?> getUserById(@PathVariable Long id) {
        User user = persistenceService.findUserById(id);
        if (user == null) {
            return ResponseEntity.status(404).body(Map.of("error", "User not found"));
        }
        return ResponseEntity.ok(user);
    }

    @GetMapping("/models/{id}")
    public ResponseEntity<?> getModelById(@PathVariable Long id) {
        Model3D model = persistenceService.findModelById(id);
        if (model == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Model not found"));
        }
        String authorName = "Anonymous user";
        if (model.getUserId() != null) {
            User author = persistenceService.findUserById(model.getUserId());
            if (author != null) {
                authorName = author.getName();
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", model.getId());
        result.put("title", model.getTitle());
        result.put("description", model.getDescription());
        result.put("fileUrl", model.getFileUrl());
        result.put("userId", model.getUserId());
        result.put("authorName", authorName);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/models")
    public ResponseEntity<?> createModel(
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            @RequestParam Long userId,
            @RequestParam(value = "modelFile", required = false) MultipartFile modelFile
    ) {
        try {
            String cloudUrl = null;
            if (modelFile != null && !modelFile.isEmpty()) {
                cloudUrl = cloudinaryService.uploadFile(modelFile, "gallery", "raw");
            }
            Model3D model = Model3D.builder()
                    .title(title)
                    .description(description)
                    .fileUrl(cloudUrl)
                    .userId(userId)
                    .build();
            return ResponseEntity.ok(persistenceService.saveModel(model));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error saving model"));
        }
    }

    @DeleteMapping("/models/{id}")
    public ResponseEntity<?> deleteModel(@PathVariable Long id) {
        if (!persistenceService.deleteModelById(id)) {
            return ResponseEntity.status(404).body(Map.of("error", "This model does not exist"));
        }
        return ResponseEntity.ok(Map.of("message", "Model successfully deleted from database"));
    }

    @PutMapping("/models/{id}")
    public ResponseEntity<?> updateModel(
            @PathVariable Long id,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String description,
            @RequestParam(value = "modelFile", required = false) MultipartFile modelFile
    ) {
        Model3D model = persistenceService.findModelById(id);
        if (model == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Model not found"));
        }
        if (title != null && !title.isBlank()) model.setTitle(title);
        if (description != null && !description.isBlank()) model.setDescription(description);
        if (modelFile != null && !modelFile.isEmpty()) {
            model.setFileUrl(cloudinaryService.uploadFile(modelFile, "gallery", "raw"));
        }
        persistenceService.saveModel(model);
        return ResponseEntity.ok(Map.of("message", "The model has been successfully updated!", "model", model));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<?> updateUser(
            @PathVariable Long id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String password,
            @RequestParam(value = "iconFile", required = false) MultipartFile iconFile
    ) {
        User user = persistenceService.findUserById(id);
        if (user == null) {
            return ResponseEntity.status(404).body(Map.of("error", "User not found"));
        }
        if (name != null && !name.isBlank()) user.setName(name);
        if (password != null && !password.isBlank()) {
            user.setPassword(passwordEncoder.encode(password));
        }
        if (iconFile != null && !iconFile.isEmpty()) {
            user.setIcon(cloudinaryService.uploadFile(iconFile, "icons", "image"));
        }
        persistenceService.saveUser(user);

        Map<String, Object> updatedUser = Map.of(
                "userId", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "icon", user.getIcon() != null ? user.getIcon() : ""
        );
        return ResponseEntity.ok(Map.of("message", "User successfully updated!", "user", updatedUser));
    }

    @PostMapping("/users/{id}/save-model")
    public ResponseEntity<?> toggleSaveModel(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object rawModelId = body != null ? body.get("modelId") : null;
        if (rawModelId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Missing modelId"));
        }

        final Long modelId;
        try {
            modelId = rawModelId instanceof Number num
                    ? num.longValue()
                    : Long.valueOf(rawModelId.toString().trim());
        } catch (NumberFormatException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid modelId"));
        }

        List<Long> updatedIds = persistenceService.toggleSavedModel(id, modelId);
        if (updatedIds == null) {
            return ResponseEntity.status(404).body(Map.of("error", "User or model not found"));
        }
        return ResponseEntity.ok(Map.of("savedModels", updatedIds));
    }

    @GetMapping("/users/{id}/saved-models")
    public ResponseEntity<?> getSavedModels(@PathVariable Long id) {
        List<Model3D> saved = persistenceService.getSavedModels(id);
        if (saved == null) {
            return ResponseEntity.status(404).body(Map.of("error", "User not found"));
        }
        return ResponseEntity.ok(saved);
    }
}