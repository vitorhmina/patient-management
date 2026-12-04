package com.pm.billingservice.grpc;

import billing.BillingResponse;
import billing.BillingServiceGrpc.BillingServiceImplBase;
import com.pm.billingservice.model.BillingAccount;
import com.pm.billingservice.service.BillingAccountService;
import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

import java.util.UUID;

@Slf4j
@GrpcService
public class BillingGrpcService extends BillingServiceImplBase{

    private final BillingAccountService billingAccountService;

    public BillingGrpcService(BillingAccountService billingAccountService) {
        this.billingAccountService = billingAccountService;
    }

    @Override
    public void createBillingAccount(billing.BillingRequest billingRequest,
                                     StreamObserver<BillingResponse> responseStreamObserver) {

        log.info("createBillingAccount request received {}", billingRequest.toString());
        BillingAccount account = billingAccountService.openAccount(UUID.fromString(billingRequest.getPatientId()));

        BillingResponse billingResponse = BillingResponse.newBuilder()
                .setAccountId(account.getId().toString())
                .setStatus(account.getClosedAt() == null ? "ACTIVE" : "CLOSED")
                .build();

        responseStreamObserver.onNext(billingResponse);
        responseStreamObserver.onCompleted();
    }
}
