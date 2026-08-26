package com.custom.takeout.controller;

import java.util.Map;
import com.custom.takeout.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public Result<Map<String,String>> health() {
        Map<String,String> healthData = Map.of(
            "status","UP",
            "application","takeout-server"
        );
        return Result.success(healthData);
    }
}