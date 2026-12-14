package com.gym.controller;

import com.gym.service.MembershipPricingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/pricing")
public class PricingController {

    private final MembershipPricingService pricingService;

    public PricingController(MembershipPricingService pricingService) {
        this.pricingService = pricingService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getPricingCatalog() {
        return ResponseEntity.ok(pricingService.getPricingCatalog());
    }
}
