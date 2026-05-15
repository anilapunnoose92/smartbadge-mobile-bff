package com.emirates.smartbadge.mobilebff.controller;

import com.emirates.smartbadge.mobilebff.service.ProfileService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
public class ProfileController {
    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @PostMapping(value = "/bff/v1/me", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<Map<String, Object>> getCurrentUserProfile(@RequestHeader(value = "Accept-Language", required = false) String language) {
        return profileService.getCurrentUserProfile(language);
    }
}
