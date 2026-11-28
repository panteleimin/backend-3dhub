package com.threedhub.entity;

public enum OrderStatus {
    OPEN,
    IN_PROGRESS,
    COMPLETED;

    public String toApiValue() {
        return switch (this) {
            case OPEN -> "open";
            case IN_PROGRESS -> "in-progress";
            case COMPLETED -> "completed";
        };
    }
}