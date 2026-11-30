package com.example.careercontactapi.NotificationManagement.datalayer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Integer> {
    List<Notification> findAllByUserIdOrderByDateSentDesc(String userId);
}