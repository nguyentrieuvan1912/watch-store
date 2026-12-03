package iuh.fit.watchstore.controller.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import iuh.fit.watchstore.dto.ChatRequest;
import iuh.fit.watchstore.dto.ChatResponse;
import iuh.fit.watchstore.exception.InvalidOperationException;
import iuh.fit.watchstore.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
@Tag(name = "4. AI Recommendations & Chat", description = "Gợi ý đồng hồ cá nhân hóa theo ngữ cảnh bằng AI Vector Store và Trợ lý AI Gemini")
public class ChatController {

    private static final String AI_CHAT_SESSION_KEY = "AI_CHAT_CONVERSATION_ID";
    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    @Operation(summary = "Gửi câu hỏi cho Trợ lý AI Watch Store", description = "Tư vấn đồng hồ theo ngữ cảnh (RAG + Function Calling) dựa trên dữ liệu tồn kho và giá thực tế.")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request, HttpServletRequest httpServletRequest) {
        if (request == null || request.getMessage() == null || request.getMessage().isBlank()) {
            throw new InvalidOperationException("Nội dung tin nhắn không được để trống.");
        }
        HttpSession session = httpServletRequest.getSession(true);
        String chatId = (String) session.getAttribute(AI_CHAT_SESSION_KEY);
        if (chatId == null || chatId.isBlank()) {
            chatId = session.getId() != null ? session.getId() : UUID.randomUUID().toString();
            session.setAttribute(AI_CHAT_SESSION_KEY, chatId);
        }
        ChatResponse response = chatService.chat(request, chatId);
        return ResponseEntity.ok(response);
    }
}
