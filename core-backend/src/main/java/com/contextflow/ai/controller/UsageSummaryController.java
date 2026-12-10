package com.contextflow.ai.controller;

import com.contextflow.ai.dto.UsageSummaryResponse;
import com.contextflow.ai.usage.UsageSummaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class UsageSummaryController {
    private final UsageSummaryService usageSummaryService;

    @GetMapping("/usage-summary")
    public UsageSummaryResponse getUsageSummary(
            @RequestParam(name = "periodYm", required = false) String periodYm) {
        return usageSummaryService.getSummary(periodYm);
    }
}
