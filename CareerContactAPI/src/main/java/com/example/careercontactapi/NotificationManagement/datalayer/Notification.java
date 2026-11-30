
package com.example.careercontactapi.NotificationManagement.datalayer;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "job_posting_id")
    private Integer jobPostingId;

    @Column(name = "job_name")
    private String jobName;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type")
    private NotificationType notificationType;

    @Column(name = "date_sent")
    private LocalDateTime dateSent;

    @Column(name = "has_been_read", nullable = false)
    @Builder.Default
    private boolean isRead = false;
}
