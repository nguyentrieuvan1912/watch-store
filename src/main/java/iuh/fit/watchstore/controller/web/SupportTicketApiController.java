package iuh.fit.watchstore.controller.web;

import iuh.fit.watchstore.entity.SupportTicket;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.TicketStatus;
import iuh.fit.watchstore.repository.SupportTicketRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.security.CustomUserDetails;
import iuh.fit.watchstore.service.SupportTicketAiService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/support-tickets")
@RequiredArgsConstructor
public class SupportTicketApiController {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final SupportTicketRepository supportTicketRepository;
    private final UserRepository userRepository;
    private final SupportTicketAiService supportTicketAiService;

    public record CreateTicketRequest(String customerName, String customerContact, String message) {}

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> createTicket(@RequestBody CreateTicketRequest request) {
        Map<String, Object> response = new LinkedHashMap<>();
        if (request == null || request.message() == null || request.message().isBlank()) {
            response.put("success", false);
            response.put("message", "Vui lòng nhập nội dung cần nhân viên hỗ trợ.");
            return ResponseEntity.badRequest().body(response);
        }

        User currentUser = resolveCurrentUser();

        String name = request.customerName() != null ? request.customerName().trim() : "";
        String contact = request.customerContact() != null ? request.customerContact().trim() : "";

        if (currentUser != null) {
            if (name.isEmpty()) {
                name = (currentUser.getFullName() != null && !currentUser.getFullName().isBlank())
                        ? currentUser.getFullName().trim()
                        : currentUser.getEmail();
            }
            if (contact.isEmpty()) {
                contact = (currentUser.getPhone() != null && !currentUser.getPhone().isBlank())
                        ? currentUser.getPhone().trim() + " (" + currentUser.getEmail() + ")"
                        : currentUser.getEmail();
            }
        } else {
            if (name.isEmpty() || contact.isEmpty()) {
                response.put("success", false);
                response.put("message", "Vui lòng nhập Họ tên và Số điện thoại/Email để nhân viên có thể liên hệ lại.");
                return ResponseEntity.badRequest().body(response);
            }
        }

        String cleanMessage = request.message().trim();
        if (cleanMessage.length() > 1000) {
            cleanMessage = cleanMessage.substring(0, 1000);
        }

        // 1. Lưu SupportTicket ban đầu với trạng thái OPEN
        SupportTicket ticket = SupportTicket.builder()
                .user(currentUser)
                .customerName(name)
                .customerContact(contact)
                .message(cleanMessage)
                .status(TicketStatus.OPEN)
                .handledByAi(false)
                .build();

        SupportTicket saved = supportTicketRepository.save(ticket);

        // 2. Hybrid AI First-Line: thử để Gemini AI phân loại và tự trả lời nếu thuộc phạm vi chung
        Optional<String> aiReplyOpt = supportTicketAiService.tryAutoReply(cleanMessage);
        if (aiReplyOpt.isPresent()) {
            saved.setAdminReply(aiReplyOpt.get());
            saved.setHandledByAi(true);
            saved.setRepliedAt(LocalDateTime.now());
            saved.setStatus(TicketStatus.REPLIED);
            saved = supportTicketRepository.save(saved);

            response.put("success", true);
            response.put("handledByAi", true);
            response.put("escalated", false);
            response.put("message", "Trợ lý AI CSKH đã phản hồi yêu cầu #" + saved.getId() + ".");
            response.put("ticket", toDto(saved));
            return ResponseEntity.ok(response);
        }

        // 3. Human Handoff (ESCALATE hoặc lỗi API fallback): giữ nguyên status = OPEN cho Admin xử lý
        response.put("success", true);
        response.put("handledByAi", false);
        response.put("escalated", true);
        response.put("autoNotice", SupportTicketAiService.HUMAN_HANDOFF_NOTICE);
        response.put("message", "Yêu cầu #" + saved.getId() + " đã được chuyển tới chuyên viên CSKH.");
        response.put("ticket", toDto(saved));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> getMyTickets() {
        Map<String, Object> response = new LinkedHashMap<>();
        User currentUser = resolveCurrentUser();

        if (currentUser == null) {
            response.put("authenticated", false);
            response.put("tickets", Collections.emptyList());
            return ResponseEntity.ok(response);
        }

        List<Map<String, Object>> tickets = supportTicketRepository
                .findByUser_IdOrderByCreatedAtAsc(currentUser.getId())
                .stream()
                .map(this::toDto)
                .toList();

        response.put("authenticated", true);
        response.put("customerName", currentUser.getFullName());
        response.put("tickets", tickets);
        return ResponseEntity.ok(response);
    }

    private Map<String, Object> toDto(SupportTicket t) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", t.getId());
        map.put("customerName", t.getCustomerName());
        map.put("customerContact", t.getCustomerContact());
        map.put("message", t.getMessage());
        map.put("adminReply", t.getAdminReply());
        map.put("handledByAi", Boolean.TRUE.equals(t.getHandledByAi()));
        map.put("status", t.getStatus() != null ? t.getStatus().name() : TicketStatus.OPEN.name());
        map.put("createdAt", t.getCreatedAt() != null ? t.getCreatedAt().format(TIME_FMT) : "");
        map.put("repliedAt", t.getRepliedAt() != null ? t.getRepliedAt().format(TIME_FMT) : "");
        return map;
    }

    private User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof CustomUserDetails details && details.getUser() != null) {
            return userRepository.findById(details.getUser().getId()).orElse(details.getUser());
        }
        if (principal instanceof OAuth2User oauth2User) {
            String email = oauth2User.getAttribute("email");
            if (email != null && !email.isBlank()) {
                return userRepository.findByEmail(email.trim()).orElse(null);
            }
        }
        if (auth.getName() != null && !auth.getName().isBlank()) {
            return userRepository.findByEmail(auth.getName().trim()).orElse(null);
        }
        return null;
    }
}
