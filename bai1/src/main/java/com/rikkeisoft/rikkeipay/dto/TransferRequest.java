package com.rikkeisoft.rikkeipay.dto;

import com.rikkeisoft.rikkeipay.validation.ValidBankCode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Data Transfer Object (DTO) representing a bank transfer request.
 * Contains input validation rules to ensure domain integrity and security before processing.
 *
 * @param senderAccountId       Unique ID of the sender's account.
 * @param receiverAccountNumber Account number of the recipient.
 * @param bankCode              Bank code of the recipient's bank (e.g., VCB, TCB, MB, etc.).
 * @param amount                The transfer amount (must be strictly greater than 10,000 VND).
 * @param description           Optional description or note for the transaction.
 */
public record TransferRequest(
        @NotBlank(message = "ID tài khoản nguồn (senderAccountId) không được để trống")
        String senderAccountId,

        @NotBlank(message = "Số tài khoản nhận (receiverAccountNumber) không được để trống")
        String receiverAccountNumber,

        @NotBlank(message = "Mã ngân hàng (bankCode) không được để trống")
        @ValidBankCode
        String bankCode,

        @NotNull(message = "Số tiền chuyển khoản (amount) không được để trống")
        @DecimalMin(value = "10000", inclusive = false, message = "Số tiền chuyển khoản phải lớn hơn 10,000 VND")
        BigDecimal amount,

        @Size(max = 250, message = "Nội dung chuyển khoản (description) không vượt quá 250 ký tự")
        String description
) {
}
