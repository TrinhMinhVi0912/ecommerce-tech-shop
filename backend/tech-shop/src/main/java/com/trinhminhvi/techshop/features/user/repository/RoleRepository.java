package com.trinhminhvi.techshop.features.user.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trinhminhvi.techshop.features.user.entity.Role;
@Repository
public interface RoleRepository extends JpaRepository<Role,Integer>{
    Optional<Role> findByName(String name);
}
