package com.pm.billingservice.controller;

import com.pm.billingservice.model.BillingAccount;
import com.pm.billingservice.service.BillingAccountService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/billing-accounts")
public class BillingAccountController {

    private final BillingAccountService billingAccountService;

    public BillingAccountController(BillingAccountService billingAccountService) {
        this.billingAccountService = billingAccountService;
    }

    @GetMapping("/{patientId}")
    public ResponseEntity<BillingAccount> getAccount(@PathVariable UUID patientId) {
        return ResponseEntity.of(billingAccountService.findAccount(patientId));
    }
}
