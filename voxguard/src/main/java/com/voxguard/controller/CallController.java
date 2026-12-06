package com.voxguard.controller;

import com.voxguard.dto.CallDetailResponse;
import com.voxguard.dto.PagedCallsResponse;
import com.voxguard.entity.CallStatus;
import com.voxguard.entity.Severity;
import com.voxguard.service.CallQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/calls")
public class CallController {

    private final CallQueryService callQueryService;

    public CallController(CallQueryService callQueryService) {
        this.callQueryService = callQueryService;
    }

    @GetMapping
    public ResponseEntity<PagedCallsResponse> listCalls(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) CallStatus status,
        @RequestParam(required = false) Severity severity
    ) {
        return ResponseEntity.ok(callQueryService.searchCalls(page, size, search, status, severity));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CallDetailResponse> getCall(@PathVariable("id") String id) {
        return ResponseEntity.ok(callQueryService.getCallByCallId(id));
    }
}
