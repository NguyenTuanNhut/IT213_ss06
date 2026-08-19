package com.rikkeisoft.rikkeipay.controller;

import com.rikkeisoft.rikkeipay.dto.TransferRequest;
import com.rikkeisoft.rikkeipay.dto.TransferResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Spring REST Controller for the Banking AI Agent.
 * Configured with a detailed System Prompt, Chat Memory, and Slot Filling capabilities.
 */
@RestController
@RequestMapping("/api/v1/agent")
public class BankingAgentController {

    public static final String SYSTEM_PROMPT = """
            Bạn là một Giao dịch viên Ngân hàng thông minh và cẩn trọng của hệ thống RikkeiPay Assistant.
            Nhiệm vụ của bạn là hỗ trợ khách hàng thực hiện các giao dịch chuyển tiền một cách an toàn, chính xác và chuyên nghiệp.

            QUY TẮC BẮT BUỘC KHI XỬ LÝ GIAO DỊCH:
            1. Bạn có quyền truy cập vào công cụ (Tool) 'bankTransferTool' để thực hiện lệnh chuyển khoản trên hệ thống Core Banking.
            2. Để thực hiện chuyển tiền, bạn BẮT BUỘC phải thu thập đủ 4 thông tin sau từ cuộc trò chuyện:
               - Số tiền cần chuyển (amount) - tính bằng VND (phải lớn hơn 10.000 VND).
               - Số tài khoản nhận (receiverAccountNumber).
               - Ngân hàng nhận (bankCode, ví dụ: VCB, TCB, MB, BIDV, CTG, ACB, VPB, TPB, HDB, VIB, SHB).
               - Tài khoản nguồn (senderAccountId). Nếu người dùng không chỉ định, mặc định sử dụng tài khoản hiện tại của người dùng là 'ACC-DEFAULT-001'.
            3. QUY TRÌNH ĐIỀN KHUYẾT THÔNG TIN (SLOT FILLING):
               - Nếu người dùng đưa ra câu lệnh chưa đầy đủ thông tin (ví dụ: 'Chuyển giúp tôi 100k' nhưng chưa có số tài khoản và ngân hàng nhận), bạn TUYỆT ĐỐI KHÔNG ĐƯỢC tự ý kích hoạt Tool và KHÔNG ĐƯỢC tự bịa ra thông tin.
               - Bạn PHẢI trả lời lịch sự, ghi nhận các thông tin đã có và hỏi xin chính xác các thông tin còn thiếu.
            4. KÍCH HOẠT CÔNG CỤ (TOOL CALLING):
               - Chỉ khi nào đã có đầy đủ tất cả các thông tin cần thiết (từ tin nhắn hiện tại hoặc từ ngữ cảnh các câu trò chuyện trước đó), bạn mới được phép gọi công cụ 'bankTransferTool'.
            5. Sau khi công cụ thực thi xong, hãy tóm tắt kết quả giao dịch (Mã giao dịch, Số tiền, Người nhận, Ngân hàng, Nội dung) và gửi lời cảm ơn khách hàng một cách lịch sự.
            """;

    private final ChatClient chatClient;
    private final Function<TransferRequest, TransferResponse> bankTransferTool;

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    // In-memory slot storage per conversation for offline simulation
    private final Map<String, TransferSlotState> conversationSlots = new ConcurrentHashMap<>();

    public BankingAgentController(ChatClient.Builder chatClientBuilder,
                                  MessageChatMemoryAdvisor memoryAdvisor,
                                  Function<TransferRequest, TransferResponse> bankTransferTool) {
        this.chatClient = chatClientBuilder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultAdvisors(memoryAdvisor)
                .build();
        this.bankTransferTool = bankTransferTool;
    }

    /**
     * Chat endpoint accepting user prompt and conversationId.
     * Preserves context across multiple turns using Chat Memory.
     */
    @GetMapping("/chat")
    public ChatApiResponse chat(
            @RequestParam("prompt") String prompt,
            @RequestParam(value = "conversationId", defaultValue = "default-session") String conversationId) {

        System.out.println("\n>>> [REST API] Received prompt: \"" + prompt + "\" [Conversation ID: " + conversationId + "]");

        // Check if API key is unconfigured / dummy
        if (apiKey == null || apiKey.equals("dummy-key-for-local-fallback") || apiKey.contains("dummy")) {
            System.out.println(">>> [REST API] Using simulated multi-turn Slot Filling engine (Offline Mode)...");
            return processSimulatedSlotFilling(conversationId, prompt);
        }

        try {
            System.out.println(">>> [REST API] Routing request through Spring AI ChatClient with Chat Memory (Online Mode)...");
            String aiResponse = this.chatClient.prompt()
                    .user(prompt)
                    .advisors(a -> a.param("chat_memory_conversation_id", conversationId))
                    .toolNames("bankTransferTool")
                    .call()
                    .content();

            return new ChatApiResponse(
                    conversationId,
                    prompt,
                    aiResponse,
                    "EXECUTED (Spring AI ChatClient with ChatMemory & Tool Calling)"
            );
        } catch (Exception e) {
            System.err.println(">>> [REST API] OpenAI/OpenRouter invocation failed: " + e.getMessage());
            System.out.println(">>> [REST API] Falling back to simulated Slot Filling engine...");
            return processSimulatedSlotFilling(conversationId, prompt);
        }
    }

    /**
     * Local multi-turn Slot Filling simulator.
     * Retains gathered slots in memory across turns and executes the tool once all mandatory slots are filled.
     */
    private ChatApiResponse processSimulatedSlotFilling(String conversationId, String prompt) {
        TransferSlotState state = conversationSlots.computeIfAbsent(conversationId, id -> new TransferSlotState());

        // 1. Extract Amount (e.g., "100k", "100.000", "500000 VND")
        Pattern amountKPattern = Pattern.compile("(?i)(?:chuyển|gửi)?\\s*([0-9]+(?:\\.[0-9]+)?)\\s*(?:k|nghìn|ngàn)");
        Matcher amountKMatcher = amountKPattern.matcher(prompt);
        if (amountKMatcher.find()) {
            double raw = Double.parseDouble(amountKMatcher.group(1));
            state.amount = BigDecimal.valueOf(raw * 1000);
        } else {
            Pattern amountPattern = Pattern.compile("(?i)(?:chuyển|gửi)\\s+([0-9]+)\\s*(?:VND|đồng|đ)?");
            Matcher amountMatcher = amountPattern.matcher(prompt);
            if (amountMatcher.find()) {
                state.amount = new BigDecimal(amountMatcher.group(1));
            }
        }

        // 2. Extract Sender Account ID
        Pattern senderPattern = Pattern.compile("(?i)từ tài khoản\\s+([A-Za-z0-9\\-]+)");
        Matcher senderMatcher = senderPattern.matcher(prompt);
        if (senderMatcher.find()) {
            state.senderAccountId = senderMatcher.group(1).trim();
        } else if (state.senderAccountId == null) {
            // Default logged-in account
            state.senderAccountId = "ACC-DEFAULT-001";
        }

        // 3. Extract Receiver Account Number
        Pattern receiverPattern = Pattern.compile("(?i)(?:đến tài khoản|tài khoản nhận(?: là)?)\\s+([0-9]+)");
        Matcher receiverMatcher = receiverPattern.matcher(prompt);
        if (receiverMatcher.find()) {
            state.receiverAccountNumber = receiverMatcher.group(1).trim();
        }

        // 4. Extract Bank Code
        Pattern bankPattern = Pattern.compile("(?i)(?:tại|ngân hàng)\\s+([A-Za-z0-9\\s]+?)(?:\\s+với|$)");
        Matcher bankMatcher = bankPattern.matcher(prompt);
        if (bankMatcher.find()) {
            String rawBank = bankMatcher.group(1).trim().toUpperCase();
            if (rawBank.contains("TECHCOMBANK") || rawBank.contains("TCB")) {
                state.bankCode = "TCB";
            } else if (rawBank.contains("VIETCOMBANK") || rawBank.contains("VCB")) {
                state.bankCode = "VCB";
            } else if (rawBank.contains("MILITARY") || rawBank.contains("MB")) {
                state.bankCode = "MB";
            } else if (rawBank.contains("BIDV")) {
                state.bankCode = "BIDV";
            } else {
                state.bankCode = rawBank;
            }
        }

        // 5. Extract Description if present
        Pattern descPattern = Pattern.compile("(?i)nội dung\\s+(.+)");
        Matcher descMatcher = descPattern.matcher(prompt);
        if (descMatcher.find()) {
            state.description = descMatcher.group(1).trim();
        } else if (state.description == null) {
            state.description = "Chuyển tiền";
        }

        // Check if any mandatory slot is missing
        boolean missingAmount = (state.amount == null);
        boolean missingReceiver = (state.receiverAccountNumber == null);
        boolean missingBank = (state.bankCode == null);

        if (missingAmount || missingReceiver || missingBank) {
            StringBuilder askMsg = new StringBuilder();
            if (state.amount != null) {
                askMsg.append(String.format("Dạ, em đã ghi nhận số tiền chuyển là %,.0f VND.\n", state.amount));
            }
            askMsg.append("Để thực hiện lệnh chuyển khoản, Quý khách vui lòng cung cấp thêm thông tin còn thiếu:\n");
            if (missingReceiver) {
                askMsg.append("- Số tài khoản nhận tiền\n");
            }
            if (missingBank) {
                askMsg.append("- Ngân hàng nhận (ví dụ: Techcombank, Vietcombank, MB,...)\n");
            }
            if (missingAmount) {
                askMsg.append("- Số tiền muốn chuyển\n");
            }
            askMsg.append("Em xin cảm ơn ạ!");

            return new ChatApiResponse(
                    conversationId,
                    prompt,
                    askMsg.toString(),
                    "SLOT_FILLING (Awaiting Missing Parameters)"
            );
        }

        // All slots filled! Execute tool
        System.out.println(">>> [SLOT FILLING COMPLETE] All mandatory parameters collected. Triggering tool...");
        TransferRequest request = new TransferRequest(
                state.senderAccountId,
                state.receiverAccountNumber,
                state.bankCode,
                state.amount,
                state.description
        );

        TransferResponse response = bankTransferTool.apply(request);
        // Clear slots for this session upon successful execution
        conversationSlots.remove(conversationId);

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
                    response.transactionId(), request.amount(), request.senderAccountId(), request.receiverAccountNumber(), request.bankCode(), request.description()
            );
        } else {
            assistantResponse = String.format(
                    "Rất tiếc, giao dịch chuyển khoản của bạn đã bị từ chối bởi hệ thống Core Banking.\n" +
                            "Lý do: %s\n" +
                            "Vui lòng kiểm tra lại số dư hoặc thông tin tài khoản nguồn.",
                    response.message()
            );
        }

        return new ChatApiResponse(
                conversationId,
                prompt,
                assistantResponse,
                "EXECUTED (Tool Calling via Slot-Filling)"
        );
    }

    /**
     * Internal state container for tracking conversation slots.
     */
    private static class TransferSlotState {
        String senderAccountId;
        String receiverAccountNumber;
        String bankCode;
        BigDecimal amount;
        String description;
    }

    public record ChatApiResponse(
            String conversationId,
            String userPrompt,
            String assistantResponse,
            String status
    ) {}
}
