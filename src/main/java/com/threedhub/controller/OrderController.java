package com.threedhub.controller;

import com.threedhub.entity.Order;
import com.threedhub.entity.OrderStatus;
import com.threedhub.entity.User;
import com.threedhub.service.CloudinaryService;
import com.threedhub.service.StorePersistenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class OrderController {

    private final StorePersistenceService persistenceService;
    private final CloudinaryService cloudinaryService;

    @PostMapping("/orders")
    public ResponseEntity<?> createOrder(@RequestBody Map<String, Object> body) {
        try {
            String title = (String) body.get("title");
            String description = (String) body.get("description");
            Long customerId = Long.valueOf(body.get("customerId").toString());
            long daysToComplete = Long.parseLong(body.get("daysToComplete").toString());

            Order order = persistenceService.createOrder(title, description, customerId, daysToComplete);
            return ResponseEntity.ok(order);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error creating order"));
        }
    }

    @GetMapping("/orders")
    public ResponseEntity<?> getOpenOrders() {
        try {
            List<Order> orders = persistenceService.findOpenOrders();
            return ResponseEntity.ok(orders);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error loading orders"));
        }
    }

    @PutMapping("/orders/{id}/take")
    public ResponseEntity<?> takeOrder(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        try {
            Long workerId = Long.valueOf(body.get("workerId").toString());
            Order order = persistenceService.findOrderById(id);
            if (order == null) {
                return ResponseEntity.status(404).body(Map.of("error", "Order not found"));
            }
            if (order.getStatus() != OrderStatus.OPEN) {
                return ResponseEntity.badRequest().body(Map.of("error", "Someone has already taken this order!"));
            }

            User worker = persistenceService.findUserById(workerId);
            order.setWorker(worker);
            order.setStatus(OrderStatus.IN_PROGRESS);
            persistenceService.saveOrder(order);

            return ResponseEntity.ok(Map.of("message", "You have successfully taken the order!", "order", order));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error while taking order"));
        }
    }

    @PutMapping("/orders/{id}/complete")
    public ResponseEntity<?> completeOrder(
            @PathVariable Long id,
            @RequestParam(value = "glbOrderFile", required = false) MultipartFile glbOrderFile,
            @RequestParam(value = "fbxOrderFile", required = false) MultipartFile fbxOrderFile
    ) {
        try {
            Order order = persistenceService.findOrderById(id);
            if (order == null) {
                return ResponseEntity.status(404).body(Map.of("error", "Order not found"));
            }
            if (order.getStatus() != OrderStatus.IN_PROGRESS) {
                return ResponseEntity.badRequest().body(Map.of("error", "This order is not in progress or the time has expired!"));
            }

            if (glbOrderFile != null && !glbOrderFile.isEmpty()) {
                order.setGlbFileUrl(cloudinaryService.uploadFile(glbOrderFile, "orders", "raw"));
            }
            if (fbxOrderFile != null && !fbxOrderFile.isEmpty()) {
                order.setFbxFileUrl(cloudinaryService.uploadFile(fbxOrderFile, "orders", "raw"));
            }

            if (order.getGlbFileUrl() == null && order.getFbxFileUrl() == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "You must upload at least one file (.glb or .fbx)"));
            }

            order.setStatus(OrderStatus.COMPLETED);
            persistenceService.saveOrder(order);
            return ResponseEntity.ok(Map.of("message", "The work has been successfully submitted!", "order", order));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Server error when submitting work"));
        }
    }

    @GetMapping("/users/{id}/my-orders")
    public ResponseEntity<?> getUserOrders(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(persistenceService.findUserOrders(id));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error loading user orders"));
        }
    }
}