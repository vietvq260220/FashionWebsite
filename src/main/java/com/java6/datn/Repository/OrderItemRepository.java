package com.java6.datn.Repository;


import com.java6.datn.Entity.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Integer> {
    List<OrderItem> findByOrderOrderId(Integer orderId);

    @Query(value = "SELECT TOP 1 oi.ProductID " +
            "FROM OrderItems oi " +
            "JOIN Orders o ON oi.OrderID = o.OrderID " +
            "WHERE o.Status = 'Pending' " +
            "GROUP BY oi.ProductID " +
            "ORDER BY SUM(oi.Quantity) DESC",
            nativeQuery = true)
    Integer findBestSellingProductId();
}

