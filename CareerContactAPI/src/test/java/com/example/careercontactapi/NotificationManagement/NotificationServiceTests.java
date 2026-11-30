package com.example.careercontactapi.NotificationManagement;

import com.example.careercontactapi.NotificationManagement.businesslayer.NotificationService;
import com.example.careercontactapi.NotificationManagement.datalayer.Notification;
import com.example.careercontactapi.NotificationManagement.datalayer.NotificationRepository;
import com.example.careercontactapi.NotificationManagement.datalayer.NotificationType;
import com.example.careercontactapi.NotificationManagement.presentationlayer.NotificationResponseModel;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest
public class NotificationServiceTests {
    @Autowired
    private NotificationService notificationService;
    @MockBean
    private NotificationRepository notificationRepository;

    private Notification createNotification(NotificationType notifType) {
        return Notification.builder()
                .userId("user|1")
                .notificationType(notifType)
                .dateSent(LocalDateTime.now())
                .jobPostingId(1)
                .jobName("test")
                .isRead(false)
                .build();
    }

    @Test
    void getUserNotifications() {
        Notification readNotif = createNotification(NotificationType.DEADLINE);
        readNotif.setRead(true);
        when(notificationRepository.findAllByUserIdOrderByDateSentDesc(anyString())).thenReturn(List.of(
                createNotification(NotificationType.INTERVIEW),
                readNotif
        ));

        List<NotificationResponseModel> notifications = notificationService.getNotifications("user|1");

        assertEquals(1, notifications.size());
        assertEquals(NotificationType.INTERVIEW, notifications.get(0).getNotificationType());
    }

    @Test
    void readNotifications() {
        Notification notif1 = createNotification(NotificationType.INTERVIEW);
        Notification notif2 = createNotification(NotificationType.DEADLINE);
        Notification notif3 = createNotification(NotificationType.INTERVIEW);
        when(notificationRepository.findAllByUserIdOrderByDateSentDesc(anyString())).thenReturn(List.of(
                notif1,
                notif2,
                notif3
        ));

        notificationService.readNotification("user|1");

        assertTrue(notif1.isRead());
    }
}
