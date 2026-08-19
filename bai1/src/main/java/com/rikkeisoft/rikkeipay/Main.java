package com.rikkeisoft.rikkeipay;

import com.rikkeisoft.rikkeipay.dto.TransferRequest;
import com.rikkeisoft.rikkeipay.dto.TransferResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * Main application runner to demonstrate and verify the DTO design
 * and Bean Validation mechanism for bank transfer requests.
 */
public class Main {

    public static void main(String[] args) {
        // Initialize the standard Jakarta Bean Validator Factory
        System.out.println("==================================================================");
        System.out.println("   RIKKEIPAY SYSTEM: INITIALIZING DTO DATA VALIDATION ENGINE      ");
        System.out.println("==================================================================");
        
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            System.out.println("Validation Engine initialized successfully.");
            System.out.println();

            // Case 1: Invalid Transfer Request (Missing fields, invalid bank code, amount too low)
            System.out.println("------------------------------------------------------------------");
            System.out.println("TEST CASE 1: Validating an Invalid TransferRequest");
            System.out.println("Constraints to trigger: ");
            System.out.println(" - senderAccountId: blank");
            System.out.println(" - receiverAccountNumber: blank");
            System.out.println(" - bankCode: 'ABC' (invalid bank code, not in allowed list)");
            System.out.println(" - amount: 5,000 VND (less than the minimum of 10,000 VND)");
            System.out.println("------------------------------------------------------------------");

            TransferRequest invalidRequest = new TransferRequest(
                    "",                  // blank senderAccountId
                    "   ",                // blank receiverAccountNumber
                    "ABC",               // invalid bankCode
                    new BigDecimal("5000"), // amount < 10000 VND
                    "Chuyen tien mua tra sua"
            );

            validateAndPrintResult(validator, invalidRequest);

            // Case 2: Invalid Transfer Request (Missing amount, valid bank)
            System.out.println("------------------------------------------------------------------");
            System.out.println("TEST CASE 2: Validating TransferRequest with missing amount");
            System.out.println("------------------------------------------------------------------");

            TransferRequest missingAmountRequest = new TransferRequest(
                    "ACC123456",
                    "9876543210",
                    "VCB",
                    null,                // null amount
                    "Chuyen khoan lien ngan hang"
            );

            validateAndPrintResult(validator, missingAmountRequest);

            // Case 3: Valid Transfer Request
            System.out.println("------------------------------------------------------------------");
            System.out.println("TEST CASE 3: Validating a VALID TransferRequest");
            System.out.println("------------------------------------------------------------------");

            TransferRequest validRequest = new TransferRequest(
                    "ACC-SENDER-001",
                    "1903456789012",
                    "TCB",               // Valid bank code: Techcombank
                    new BigDecimal("50000"), // 50,000 VND > 10,000 VND
                    "Thanh toan hoa don dien nuoc"
            );

            boolean isValid = validateAndPrintResult(validator, validRequest);

            // Simulate Core Banking execution if validation passes
            if (isValid) {
                System.out.println("\n[SYSTEM] Validation passed! Sending request to Core Banking...");
                TransferResponse response = processTransfer(validRequest);
                System.out.println("[CORE BANKING RESPONSE] Transaction processed successfully:");
                System.out.println("  - Transaction ID : " + response.transactionId());
                System.out.println("  - Status         : " + response.status());
                System.out.println("  - Message        : " + response.message());
            } else {
                System.out.println("\n[SYSTEM] Validation failed! Transaction aborted before Core Banking execution.");
            }
            System.out.println("==================================================================");

        } catch (Exception e) {
            System.err.println("Failed to execute validation demo: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Runs the validator on a TransferRequest and prints any constraint violations found.
     *
     * @return true if valid, false otherwise.
     */
    private static boolean validateAndPrintResult(Validator validator, TransferRequest request) {
        System.out.println("Validating: " + request);
        Set<ConstraintViolation<TransferRequest>> violations = validator.validate(request);

        if (violations.isEmpty()) {
            System.out.println("\u001B[32m>>> SUCCESS: No validation violations found. DTO is valid!\u001B[0m");
            return true;
        } else {
            System.out.println("\u001B[31m>>> FAILURE: Validation blocked the request! Violations detected (" 
                    + violations.size() + "):" + "\u001B[0m");
            int i = 1;
            for (ConstraintViolation<TransferRequest> violation : violations) {
                System.out.printf("   %d. [Property: %s] -> Rejected Value: '%s' -> Reason: %s\n",
                        i++,
                        violation.getPropertyPath(),
                        violation.getInvalidValue(),
                        violation.getMessage()
                );
            }
            return false;
        }
    }

    /**
     * Mock core banking transfer processor.
     */
    private static TransferResponse processTransfer(TransferRequest request) {
        String txId = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new TransferResponse(
                txId,
                "SUCCESS",
                String.format("Successfully transferred %,.2f VND from %s to %s (%s)",
                        request.amount(), request.senderAccountId(), request.receiverAccountNumber(), request.bankCode())
        );
    }
}
