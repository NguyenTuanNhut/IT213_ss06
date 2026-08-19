package com.rikkeisoft.rikkeipay.dto;

/**
 * Data Transfer Object (DTO) representing the transaction response from Core Banking.
 */
public record TransferResponse(
        String transactionId,
        String status,
        String message
) {
}
