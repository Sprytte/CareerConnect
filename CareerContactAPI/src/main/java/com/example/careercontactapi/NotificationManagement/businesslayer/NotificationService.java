
package com.example.careercontactapi.NotificationManagement.businesslayer;

import com.example.careercontactapi.NotificationManagement.presentationlayer.NotificationResponseModel;

import java.util.List;

public interface NotificationService {
    List<NotificationResponseModel> getNotifications(String userId);
    NotificationResponseModel readNotification(Integer notificationId, String userId);
}
