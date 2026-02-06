package com.ecomm.app.ecomm.repository;

import com.ecomm.app.ecomm.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
