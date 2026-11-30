package com.example.careercontactapi.NotificationManagement.datalayer;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum NotificationType {
    STATUS_UPDATE,
    DEADLINE,
    NEW_APPLICATION,
    INTERVIEW

//    private final String value;
//
//    NotificationType(String value) {
//        this.value = value;
//    }
//
//    public String value() {
//        return value;
//    }
//
//    public static Optional<NotificationType> from(String value) {
//        if (value == null) {
//            return Optional.empty();
//        }
//
//        String normalizedValue = value.trim().toUpperCase(Locale.ROOT);
//        return Arrays.stream(values())
//                .filter(status -> status.name().equals(normalizedValue))
//                .findFirst();
//    }
}
