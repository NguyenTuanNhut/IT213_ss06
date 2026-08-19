package com.rikkeisoft.rikkeipay;

import com.rikkeisoft.rikkeipay.dto.TransferRequest;
import com.rikkeisoft.rikkeipay.dto.TransferResponse;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import java.math.BigDecimal;
import java.util.function.Function;

/**
 * Spring Boot Bootstrap class for RikkeiPay Tool Registration.
 * Demonstrates and verifies that the function bean is registered in the Spring Context
 * and its metadata description is visible to the AI framework.
 */
@SpringBootApplication
public class BankApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankApplication.class, args);
    }

    @Bean
    public CommandLineRunner verifyRegistration(ConfigurableApplicationContext context) {
        return args -> {
            System.out.println();
            System.out.println("==================================================================");
            System.out.println("   SPRING AI TOOL VERIFICATION: CHECKING BEAN REGISTRATION        ");
            System.out.println("==================================================================");

            String beanName = "bankTransferTool";

            // 1. Check if the bean exists in context
            if (context.containsBean(beanName)) {
                System.out.println("[VERIFY] SUCCESS: Bean '" + beanName + "' is registered in the Spring Context.");

                // 2. Fetch the bean type
                Object bean = context.getBean(beanName);
                System.out.println("[VERIFY] Bean type: " + bean.getClass().getName());

                // 3. Extract the metadata description via BeanDefinition
                DefaultListableBeanFactory beanFactory = (DefaultListableBeanFactory) context.getBeanFactory();
                if (beanFactory.containsBeanDefinition(beanName)) {
                    BeanDefinition bd = beanFactory.getBeanDefinition(beanName);
                    String description = bd.getDescription();
                    System.out.println("[VERIFY] Tool Metadata (@Description):");
                    System.out.println("  \"" + description + "\"");
                } else {
                    System.out.println("[VERIFY] WARNING: BeanDefinition description metadata not found.");
                }

                // 4. Test execution of the registered Tool (Function)
                @SuppressWarnings("unchecked")
                Function<TransferRequest, TransferResponse> transferTool = (Function<TransferRequest, TransferResponse>) bean;

                System.out.println("\n--- SIMULATION 1: Valid Transfer Request (Amount <= 5,000,000 VND) ---");
                TransferRequest successRequest = new TransferRequest(
                        "SENDER-1102",
                        "999988887777",
                        "VCB",
                        new BigDecimal("1500000"), // 1,500,000 VND
                        "Chuyen khoan mua dien thoai"
                );
                TransferResponse response1 = transferTool.apply(successRequest);
                System.out.println("Response Status  : " + response1.status());
                System.out.println("Transaction ID   : " + response1.transactionId());
                System.out.println("Response Message : " + response1.message());

                System.out.println("\n--- SIMULATION 2: Invalid Transfer Request (Insufficient Balance) ---");
                TransferRequest failedRequest = new TransferRequest(
                        "SENDER-1102",
                        "999988887777",
                        "VCB",
                        new BigDecimal("6000000"), // 6,000,000 VND > 5,000,000 VND
                        "Chuyen khoan mua laptop"
                );
                TransferResponse response2 = transferTool.apply(failedRequest);
                System.out.println("Response Status  : " + response2.status());
                System.out.println("Transaction ID   : " + response2.transactionId());
                System.out.println("Response Message : " + response2.message());

            } else {
                System.err.println("[VERIFY] ERROR: Bean '" + beanName + "' is NOT registered in the Spring Context.");
            }

            System.out.println("==================================================================");
            System.out.println();
        };
    }
}
