package com.threedhub.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "models_3d")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Model3D {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String fileUrl;

    @Column(nullable = false)
    private Long userId;
}