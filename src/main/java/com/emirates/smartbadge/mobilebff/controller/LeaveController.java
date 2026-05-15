package com.emirates.smartbadge.mobilebff.controller;

import com.emirates.smartbadge.mobilebff.service.LeaveService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
public class LeaveController {
    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping(value = "/smartbadge/bff/api/v1/leave", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<Map<String, Object>> getLeaveMasterData() {
        return leaveService.getLeaveMasterData();
    }

    @PostMapping(value = "/smartbadge/bff/api/v1/leave/submit", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<Map<String, Object>> submitLeaveRequest(@RequestBody Map<String, Object> request) {
        return leaveService.submitLeaveRequest(request);
    }

    @GetMapping(value = "/smartbadge/bff/api/v1/leave/requests", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<Map<String, Object>> getLeaveRequests() {
        return leaveService.getLeaveRequests();
    }
}
