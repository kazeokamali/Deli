package com.example.takeout.server.notification.internal;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(NotificationOutboxProperties.class)
public class NotificationOutboxConfig {
}
