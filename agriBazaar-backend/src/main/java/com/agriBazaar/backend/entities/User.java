package com.agriBazaar.backend.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Entity
@Setter
@Getter
@Table(name = "users")
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User implements UserDetails {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(unique = true)
    private String email;

    @Column(nullable = false)
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private String password;


    private String role; // BUYER, FARMER, ADMIN

    @JsonIgnore
    @Column(nullable = false)
    private boolean blocked;

    @JsonIgnore
    @Column(name = "auth_version", nullable = false)
    private long authVersion;

    @OneToMany(mappedBy = "user")
    @JsonIgnore
    private List<Order> orders;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL)
    @JsonIgnore
    private Cart cart;

    @OneToMany(mappedBy = "owner",cascade = {CascadeType.ALL},orphanRemoval = true)
    @JsonIgnore
    List<Auction> auctions=new ArrayList<>();

    @OneToMany(mappedBy = "user",cascade = {CascadeType.ALL},orphanRemoval = true)
    @JsonIgnore
    List<Bid> bids=new ArrayList<>();

    @Override
    @JsonIgnore
    public boolean isEnabled() {
        return !blocked;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }
}
