package com.rikkeisoft.rikkeipay.config;

import com.rikkeisoft.rikkeipay.dto.TransferRequest;
import com.rikkeisoft.rikkeipay.dto.TransferResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Function;

/**
 * Configuration class that registers the bank transfer core banking mock logic
 * as a Spring Function Bean. This Bean will be discovered and registered automatically
 * by Spring AI as a callable AI tool for LLMs.
 */
@Configuration
public class BankToolConfig {

    // Mock initial source balance of 5,000,000 VND
    private static final BigDecimal SENDER_BALANCE = new BigDecimal("5000000.00");

    /**
     * The bankTransferTool function bean.
     * Decoded by Spring AI to advertise the transfer capability to the model.
     */
    @Bean
    @Description("Executes a money transfer from a sender account (senderAccountId) to a receiver account (receiverAccountNumber) in a destination bank (bankCode) with a specific amount and description.")
    public Function<TransferRequest, TransferResponse> bankTransferTool() {
        return request -> {
            System.out.println();
            System.out.println(">>> [CORE BANKING SIMULATION] Processing Transaction Tool Call...");
            System.out.println("    Sender Account : " + request.senderAccountId());
            System.out.println("    Receiver No    : " + request.receiverAccountNumber());
            System.out.println("    Bank Code      : " + request.bankCode());
            System.out.println("    Amount         : " + request.amount() + " VND");
            System.out.println("    Description    : " + request.description());

            // 1. Balance validation
            if (request.amount().compareTo(SENDER_BALANCE) > 0) {
                System.out.println(">>> [CORE BANKING SIMULATION] ERROR: Insufficient Balance!");
                return new TransferResponse(
                        null,
                        "FAILED",
                        String.format("Giao dịch thất bại. Số dư tài khoản không đủ để chuyển %,.2f VND. (Số dư hiện có: %,.2f VND)",
                                request.amount(), SENDER_BALANCE)
                );
            }

            // 2. Successful transaction mock
            String transactionId = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            System.out.println(">>> [CORE BANKING SIMULATION] SUCCESS: Generated Transaction ID -> " + transactionId);
            return new TransferResponse(
                    transactionId,
                    "SUCCESS",
                    String.format("Chuyển khoản thành công %,.2f VND từ %s sang %s (%s). Mã giao dịch: %s",
                            request.amount(), request.senderAccountId(), request.receiverAccountNumber(), request.bankCode(), transactionId)
            );
        };
    }
}
