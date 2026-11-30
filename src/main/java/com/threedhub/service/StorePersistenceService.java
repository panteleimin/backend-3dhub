package com.threedhub.service;

import com.threedhub.entity.Model3D;
import com.threedhub.entity.Order;
import com.threedhub.entity.OrderStatus;
import com.threedhub.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class StorePersistenceService {

    @PersistenceContext
    private EntityManager em;

    //Users

    public boolean userExistsByEmail(String email) {
        Long count = em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.email = :email", Long.class)
                .setParameter("email", email)
                .getSingleResult();
        return count > 0;
    }

    public User findUserByEmail(String email) {
        List<User> users = em.createQuery(
                "SELECT u FROM User u WHERE u.email = :email", User.class)
                .setParameter("email", email)
                .setMaxResults(1)
                .getResultList();
        return users.isEmpty() ? null : users.get(0);
    }

    public User findUserById(Long id) {
        return em.find(User.class, id);
    }

    public List<User> findUsers(String search) {
        if (search != null && !search.isBlank()) {
            return em.createQuery(
                    "SELECT u FROM User u WHERE LOWER(u.name) LIKE LOWER(:search)", User.class)
                    .setParameter("search", "%" + search + "%")
                    .getResultList();
        }
        return em.createQuery("SELECT u FROM User u", User.class).getResultList();
    }

    @Transactional
    public User saveUser(User user) {
        if (user.getId() == null) {
            em.persist(user);
            return user;
        }
        return em.merge(user);
    }

    @Transactional
    public List<Long> toggleSavedModel(Long userId, Long modelId) {
        User user = em.find(User.class, userId);
        Model3D model = em.find(Model3D.class, modelId);
        if (user == null || model == null) {
            return null;
        }
        boolean removed = user.getSavedModels().removeIf(m -> m.getId().equals(modelId));
        if (!removed) {
            user.getSavedModels().add(model);
        }
        em.merge(user);
        return user.getSavedModels().stream().map(Model3D::getId).toList();
    }

    public List<Model3D> getSavedModels(Long userId) {
        User user = em.find(User.class, userId);
        if (user == null) {
            return null;
        }
        return List.copyOf(user.getSavedModels());
    }

    //3D Models

    public List<Model3D> findModels(String search, Long userId) {
        StringBuilder jpql = new StringBuilder("SELECT m FROM Model3D m WHERE 1=1");
        boolean hasSearch = search != null && !search.isBlank();

        if (hasSearch) {
            jpql.append(" AND LOWER(m.title) LIKE LOWER(:search)");
        }
        if (userId != null) {
            jpql.append(" AND m.userId = :userId");
        }

        TypedQuery<Model3D> query = em.createQuery(jpql.toString(), Model3D.class);
        if (hasSearch) {
            query.setParameter("search", "%" + search + "%");
        }
        if (userId != null) {
            query.setParameter("userId", userId);
        }
        return query.getResultList();
    }

    public Model3D findModelById(Long id) {
        return em.find(Model3D.class, id);
    }

    @Transactional
    public Model3D saveModel(Model3D model) {
        if (model.getId() == null) {
            em.persist(model);
            return model;
        }
        return em.merge(model);
    }

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public boolean deleteModelById(Long id) {
        Model3D model = entityManager.find(Model3D.class, id);
        if (model == null) {
            return false;
        }

        entityManager.createNativeQuery("DELETE FROM user_saved_models WHERE saved_model_id = :modelId")
                .setParameter("modelId", id)
                .executeUpdate();

        // 2. Видаляємо саму модель
        entityManager.remove(model);
        return true;
    }

    //Orders

    @Transactional
    public Order createOrder(String title, String description, Long customerId, long daysToComplete) {
        User customer = em.find(User.class, customerId);
        if (customer == null) {
            throw new IllegalArgumentException("Customer not found");
        }
        Order order = Order.builder()
                .title(title)
                .description(description)
                .customer(customer)
                .deadline(Instant.now().plus(daysToComplete, ChronoUnit.DAYS))
                .status(OrderStatus.OPEN)
                .build();
        em.persist(order);
        return order;
    }

    public List<Order> findOpenOrders() {
        return em.createQuery(
                        "SELECT o FROM Order o WHERE o.status = :status", Order.class)
                .setParameter("status", OrderStatus.OPEN)
                .getResultList();
    }

    public Order findOrderById(Long id) {
        return em.find(Order.class, id);
    }

    @Transactional
    public Order saveOrder(Order order) {
        if (order.getId() == null) {
            em.persist(order);
            return order;
        }
        return em.merge(order);
    }

    public List<Order> findUserOrders(Long userId) {
        return em.createQuery(
                        "SELECT o FROM Order o WHERE o.customer.id = :userId OR o.worker.id = :userId",
                        Order.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    @Transactional
    public int releaseExpiredOrders(Instant now) {
        return em.createQuery(
                        "UPDATE Order o SET o.status = :openStatus, o.worker = null " +
                                "WHERE o.status = :inProgressStatus AND o.deadline < :now")
                .setParameter("openStatus", OrderStatus.OPEN)
                .setParameter("inProgressStatus", OrderStatus.IN_PROGRESS)
                .setParameter("now", now)
                .executeUpdate();
    }
}