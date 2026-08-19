package com.rikkeisoft.rikkeipay.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Set;

/**
 * Validator implementation for {@link ValidBankCode}.
 * Checks if the provided bank code is in the system's approved partner bank list.
 */
public class BankCodeValidator implements ConstraintValidator<ValidBankCode, String> {

    // Predefined list of valid bank codes in RikkeiPay ecosystem
    private static final Set<String> VALID_BANK_CODES = Set.of(
            "VCB",  // Vietcombank
            "TCB",  // Techcombank
            "MB",   // Military Bank
            "BIDV", // BIDV
            "CTG",  // VietinBank
            "ACB",  // Asia Commercial Bank
            "VPB",  // VPBank
            "TPB",  // TPBank
            "HDB",  // HDBank
            "VIB",  // VIB
            "SHB"   // SHB
    );

    @Override
    public void initialize(ValidBankCode constraintAnnotation) {
        // Initialization logic if needed
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // If the bank code is null or blank, let @NotBlank handle it
        if (value == null || value.isBlank()) {
            return true;
        }

        // Check if the input (trimmed and uppercase) exists in the supported banks list
        String normalizedValue = value.trim().toUpperCase();
        return VALID_BANK_CODES.contains(normalizedValue);
    }
}
