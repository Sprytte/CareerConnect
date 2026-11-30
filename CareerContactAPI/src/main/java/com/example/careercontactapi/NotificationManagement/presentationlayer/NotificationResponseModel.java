
package com.example.careercontactapi.NotificationManagement.presentationlayer;

import com.example.careercontactapi.NotificationManagement.datalayer.NotificationType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponseModel {
    Integer id;
    String userId;
    String jobName;
    Integer jobPostingId;
    NotificationType notificationType;
    LocalDateTime dateSent;
    boolean read;
}
