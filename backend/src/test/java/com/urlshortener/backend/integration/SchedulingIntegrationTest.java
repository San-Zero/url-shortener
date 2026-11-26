package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.config.ScheduledTaskHolder;

public class SchedulingIntegrationTest extends IntegrationTestBase {

    @Autowired
    ObjectProvider<ScheduledTaskHolder> scheduledTaskHolders;

    @Test
    void refreshTokenCleanup_shouldBeRegisteredAsAScheduledTask() {
        List<String> tasks = scheduledTaskHolders.stream()
                .flatMap(holder -> holder.getScheduledTasks().stream())
                .map(task -> task.getTask().toString())
                .toList();

        assertThat(tasks)
                .contains("com.urlshortener.backend.application.service.RefreshTokenCleanupService.purgeExpired");
    }
}
