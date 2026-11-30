
package com.example.careercontactapi.NotificationManagement.businesslayer;

import com.example.careercontactapi.NotificationManagement.datalayer.Notification;
import com.example.careercontactapi.NotificationManagement.datalayer.NotificationRepository;
import com.example.careercontactapi.NotificationManagement.presentationlayer.NotificationResponseModel;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationServiceImpl(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Override
    public List<NotificationResponseModel> getNotifications(String userId) {
        return notificationRepository
                .findAllByUserIdOrderByDateSentDesc(userId)
                .stream()
                .filter(jobPosting -> !jobPosting.isRead())
                .map(this::toResponseModel)
                .toList();
    }

    @Override
    public NotificationResponseModel readNotification(Integer notificationId, String userId) {
        Notification notification = findOwnedNotifications(notificationId, userId);
        notification.setRead(true);

        return toResponseModel(notificationRepository.save(notification));
    }

    private Notification findOwnedNotifications(Integer notifId, String userId) {
        Notification notification = notificationRepository.findById(notifId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found"
                ));

        if (!notification.getUserId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only read your own notification."
            );
        }

        return notification;
    }
    private NotificationResponseModel toResponseModel(Notification notification) {
        return new NotificationResponseModel(
                notification.getId(),
                notification.getUserId(),
                notification.getJobName(),
                notification.getJobPostingId(),
                notification.getNotificationType(),
                notification.getDateSent(),
                notification.isRead()
        );
    }
}
