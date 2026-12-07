package com.devtrack.entity;

import com.devtrack.enums.UserRole;
import jakarta.persistence.*;


@Entity
public class Users {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String name;
    @Column(nullable = false, unique = true)
    private String email;
    private String password;
    private UserRole role;
}
