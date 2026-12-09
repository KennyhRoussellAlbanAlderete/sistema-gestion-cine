package com.cinema.auth.model;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(unique = true, nullable = false)
    private String username;

    @Column(nullable = false)
    private String password;  // almacenado con BCrypt

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String role;  // ADMIN, CASHIER, CLIENT, DOORMAN

    @Column(nullable = false)
    private Boolean enabled = true;
}
