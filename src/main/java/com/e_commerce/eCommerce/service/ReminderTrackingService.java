package com.e_commerce.eCommerce.service;

import com.e_commerce.eCommerce.repository.UserRepos;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReminderTrackingService {

    private final UserRepos userrepository;

    @Transactional
    public void saveLastLoginTime(JsonArray logindata) {

        log.info("Saving Last Reminder Time");

        if (logindata == null || logindata.isEmpty()) {
            return;
        }

        Set<Long> usrids = new HashSet<>();

        for (JsonElement jsonElement : logindata) {

            JsonObject user = jsonElement.getAsJsonObject();

            if (user.has("userId") && !user.get("userId").isJsonNull()) {
                usrids.add(user.get("userId").getAsLong());
            }
        }

        if (usrids.isEmpty()) {
            return;
        }

        int updatedCount = userrepository.updateLastReminderTime(
                usrids,
                LocalDateTime.now()
        );
    }
}