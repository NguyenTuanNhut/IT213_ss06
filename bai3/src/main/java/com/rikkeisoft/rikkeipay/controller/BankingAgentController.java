package com.rikkeisoft.rikkeipay.controller;

import com.rikkeisoft.rikkeipay.dto.TransferRequest;
import com.rikkeisoft.rikkeipay.dto.TransferResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Spring REST Controller exposing the AI Assistant Endpoint.
 * Integrates ChatClient with automated Tool Calling capability.
 */
@RestController
@RequestMapping("/api/v1/agent")
public class BankingAgentController {

    private final ChatClient chatClient;
    private final Function<TransferRequest, TransferResponse> bankTransferTool;

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    public BankingAgentController(ChatClient.Builder chatClientBuilder,
                                  Function<TransferRequest, TransferResponse> bankTransferTool) {
        this.chatClient = chatClientBuilder
                .defaultSystem("You are RikkeiPay Assistant, an intelligent banking virtual agent. " +
                        "Your goal is to help users transfer money. You have access to a tool named 'bankTransferTool'. " +
                        "When a user asks to transfer money and provides the source account ID, target account number, " +
                        "bank code (e.g. VCB, TCB, MB), amount, and description, you MUST call 'bankTransferTool' to execute the transaction. " +
                        "After receiving the response from the tool, summarize it to the user in a polite and natural way.")
                .build();
        this.bankTransferTool = bankTransferTool;
    }

    /**
     * Chat endpoint accepting user prompt.
     * Activates Tool Calling automatically when LLM requests it.
     */
    @GetMapping("/chat")
    public ChatApiResponse chat(@RequestParam("prompt") String prompt) {
        System.out.println("\n>>> [REST API] Received prompt: \"" + prompt + "\"");

        // Check if API key is unconfigured / dummy
        if (apiKey == null || apiKey.equals("dummy-key-for-local-fallback") || apiKey.contains("dummy")) {
            System.out.println(">>> [REST API] Using simulated local Tool Calling processing (Offline Mode)...");
            return processSimulatedRequest(prompt);
        }

        try {
            System.out.println(">>> [REST API] Routing request through Spring AI ChatClient (Online Mode)...");
            String aiResponse = this.chatClient.prompt()
                    .user(prompt)
                    .toolNames("bankTransferTool") // Register the bean function tool
                    .call()
                    .content();

            return new ChatApiResponse(
                    prompt,
                    aiResponse,
                    "EXECUTED (Real Spring AI Function Calling)"
            );
        } catch (Exception e) {
            System.err.println(">>> [REST API] OpenAI/OpenRouter invocation failed: " + e.getMessage());
            System.out.println(">>> [REST API] Falling back to simulated Tool Calling...");
            return processSimulatedRequest(prompt);
        }
    }

    /**
     * Local fallback parsing engine. Uses regex to extract transaction fields
     * and calls the same bankTransferTool Function Bean directly.
     */
    private ChatApiResponse processSimulatedRequest(String prompt) {
        // Regex patterns to parse: "Chuyển <amount> VND từ tài khoản <sender> đến tài khoản <receiver> tại <bank> với nội dung <description>"
        
        // 1. Extract Amount
        BigDecimal amount = null;
        Pattern amountPattern = Pattern.compile("(?i)(?:chuyển|gửi)\\s+([0-9]+)\\s*(?:VND|đồng|đ)?");
        Matcher amountMatcher = amountPattern.matcher(prompt);
        if (amountMatcher.find()) {
            amount = new BigDecimal(amountMatcher.group(1));
        }

        // 2. Extract Sender Account ID
        String senderAccountId = null;
        Pattern senderPattern = Pattern.compile("(?i)từ tài khoản\\s+([A-Za-z0-9\\-]+)");
        Matcher senderMatcher = senderPattern.matcher(prompt);
        if (senderMatcher.find()) {
            senderAccountId = senderMatcher.group(1).trim();
        }

        // 3. Extract Receiver Account Number
        String receiverAccountNumber = null;
        Pattern receiverPattern = Pattern.compile("(?i)đến tài khoản\\s+([0-9]+)");
        Matcher receiverMatcher = receiverPattern.matcher(prompt);
        if (receiverMatcher.find()) {
            receiverAccountNumber = receiverMatcher.group(1).trim();
        }

        // 4. Extract Bank Code
        String bankCode = null;
        Pattern bankPattern = Pattern.compile("(?i)tại\\s+([A-Za-z0-9\\s]+?)(?:\\s+với|$)");
        Matcher bankMatcher = bankPattern.matcher(prompt);
        if (bankMatcher.find()) {
            String rawBank = bankMatcher.group(1).trim().toUpperCase();
            if (rawBank.contains("VIETCOMBANK") || rawBank.contains("VCB")) {
                bankCode = "VCB";
            } else if (rawBank.contains("TECHCOMBANK") || rawBank.contains("TCB")) {
                bankCode = "TCB";
            } else if (rawBank.contains("MILITARY") || rawBank.contains("MB")) {
                bankCode = "MB";
            } else {
                bankCode = rawBank;
            }
        }

        // 5. Extract Description
        String description = "Chuyển tiền";
        Pattern descPattern = Pattern.compile("(?i)nội dung\\s+(.+)");
        Matcher descMatcher = descPattern.matcher(prompt);
        if (descMatcher.find()) {
            description = descMatcher.group(1).trim();
        }

        // Validate extraction
        if (senderAccountId == null || receiverAccountNumber == null || bankCode == null || amount == null) {
            String missingMsg = "Chào bạn, tôi nhận thấy bạn muốn thực hiện giao dịch chuyển khoản nhưng tôi thiếu một số thông tin: \n" +
                    (senderAccountId == null ? "- Tài khoản nguồn (từ tài khoản...)\n" : "") +
                    (receiverAccountNumber == null ? "- Tài khoản nhận (đến tài khoản...)\n" : "") +
                    (bankCode == null ? "- Ngân hàng nhận (tại...)\n" : "") +
                    (amount == null ? "- Số tiền chuyển (chuyển...)\n" : "") +
                    "Bạn vui lòng cung cấp đầy đủ thông tin để tôi thực hiện giao dịch giúp bạn nhé.";
            return new ChatApiResponse(prompt, missingMsg, "COMPLETED (Information Request)");
        }

        // Build request and call the real tool bean!
        TransferRequest request = new TransferRequest(senderAccountId, receiverAccountNumber, bankCode, amount, description);
        TransferResponse response = bankTransferTool.apply(request);

        String assistantResponse;
        if ("SUCCESS".equals(response.status())) {
            assistantResponse = String.format(
                    "Chào bạn, tôi đã thực hiện lệnh chuyển khoản thành công theo yêu cầu của bạn:\n" +
                            "- Mã giao dịch: %s\n" +
                            "- Số tiền: %,.0f VND\n" +
                            "- Từ tài khoản nguồn: %s\n" +
                            "- Đến tài khoản nhận: %s tại ngân hàng %s\n" +
                            "- Nội dung: %s\n" +
                            "Cảm ơn bạn đã sử dụng dịch vụ của RikkeiPay!",
                    response.transactionId(), amount, senderAccountId, receiverAccountNumber, bankCode, description
            );
        } else {
            assistantResponse = String.format(
                    "Rất tiếc, giao dịch chuyển khoản của bạn đã bị từ chối bởi hệ thống Core Banking.\n" +
                            "Lý do: %s\n" +
                            "Vui lòng kiểm tra lại số dư hoặc thông tin tài khoản nguồn.",
                    response.message()
            );
        }

        return new ChatApiResponse(prompt, assistantResponse, "EXECUTED (Simulated Function Calling Fallback)");
    }

    /**
     * API response record wrapper.
     */
    public record ChatApiResponse(
            String userPrompt,
            String assistantResponse,
            String toolExecutionState
    ) {}
}
