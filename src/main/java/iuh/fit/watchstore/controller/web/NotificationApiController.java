package iuh.fit.watchstore.controller.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import iuh.fit.watchstore.dto.NotificationDto;
import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.repository.NotificationRepository;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "5. Notifications & Support API", description = "Thông báo In-App cho khách hàng và Hộp thư Hỗ trợ CSKH Hybrid")
public class NotificationApiController {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Lấy danh sách 10 thông báo mới nhất", description = "Yêu cầu đăng nhập; trả về danh sách NotificationDto kèm số lượng chưa đọc.")
    public ResponseEntity<Map<String, Object>> getMyNotifications() {
        Map<String, Object> res = new LinkedHashMap<>();
        User user = resolveCurrentUser();
        if (user == null) {
            res.put("success", false);
            res.put("message", "Vui lòng đăng nhập.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(res);
        }

        List<NotificationDto> items = notificationRepository.findTop10ByUser_IdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(NotificationDto::fromEntity)
                .toList();
        long unreadCount = notificationRepository.countByUser_IdAndIsReadFalse(user.getId());
        res.put("success", true);
        res.put("unreadCount", unreadCount);
        res.put("notifications", items);
        return ResponseEntity.ok(res);
    }

    @PostMapping("/read-all")
    @Transactional
    @Operation(summary = "Đánh dấu tất cả thông báo là đã đọc")
    public ResponseEntity<Map<String, Object>> markAllAsRead() {
        Map<String, Object> res = new LinkedHashMap<>();
        User user = resolveCurrentUser();
        if (user == null) {
            res.put("success", false);
            res.put("message", "Vui lòng đăng nhập.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(res);
        }

        int updated = notificationRepository.markAllAsReadByUserId(user.getId());
        res.put("success", true);
        res.put("updatedCount", updated);
        res.put("unreadCount", 0L);
        return ResponseEntity.ok(res);
    }

    @PostMapping("/{id}/read")
    @Transactional
    @Operation(summary = "Đánh dấu một thông báo là đã đọc theo ID")
    public ResponseEntity<Map<String, Object>> markOneAsRead(@PathVariable Long id) {
        Map<String, Object> res = new LinkedHashMap<>();
        User user = resolveCurrentUser();
        if (user == null) {
            res.put("success", false);
            res.put("message", "Vui lòng đăng nhập.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(res);
        }

        notificationRepository.markAsReadByIdAndUserId(id, user.getId());
        long remaining = notificationRepository.countByUser_IdAndIsReadFalse(user.getId());
        res.put("success", true);
        res.put("unreadCount", remaining);
        return ResponseEntity.ok(res);
    }

    private User resolveCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof CustomUserDetails details && details.getUser() != null) {
            return details.getUser();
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
