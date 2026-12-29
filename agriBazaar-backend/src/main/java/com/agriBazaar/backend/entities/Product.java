package com.agriBazaar.backend.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@org.hibernate.annotations.DynamicUpdate
@Data
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private Long version;

    @NotBlank
    private String name;

    @NotBlank
    private String description;

    private double price;
    private int stock;

    private Double expectedPrice;


    private LocalDate expectedHarvestDate;

    private LocalDateTime uploadTime=LocalDateTime.now();

    @Column(name = "image_url")
    private String imageUrl;

    @ManyToOne
    @JoinColumn(name = "farmer_id")
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"password", "orders", "cart", "authorities", "email"})
    private User farmer;

}





