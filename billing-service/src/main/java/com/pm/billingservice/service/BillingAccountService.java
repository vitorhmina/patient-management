package com.pm.billingservice.service;

import com.pm.billingservice.model.BillingAccount;
import com.pm.billingservice.repository.BillingAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class BillingAccountService {

    private final BillingAccountRepository repository;

    public BillingAccountService(BillingAccountRepository repository) {
        this.repository = repository;
    }

    /**
     * Returns the patient's account, opening it if there isn't one. The same request can arrive twice: over gRPC, and
     * again over Kafka when the patient service stopped waiting for the answer.
     */
    public BillingAccount openAccount(UUID patientId) {
        return repository.findByPatientId(patientId).orElseGet(() -> {
            try {
                return repository.save(new BillingAccount(patientId));
            } catch (DataIntegrityViolationException e) {
                // Another request opened the account at the same moment
                return repository.findByPatientId(patientId).orElseThrow(() -> e);
            }
        });
    }

    /** Also works if the request to open the account hasn't arrived yet: that request then finds it already closed. */
    public void closeAccount(UUID patientId) {
        BillingAccount account = openAccount(patientId);
        account.close();
        repository.save(account);
    }

    public Optional<BillingAccount> findAccount(UUID patientId) {
        return repository.findByPatientId(patientId);
    }
}
