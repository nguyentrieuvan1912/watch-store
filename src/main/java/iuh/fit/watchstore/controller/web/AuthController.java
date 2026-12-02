package iuh.fit.watchstore.controller.web;

import iuh.fit.watchstore.entity.User;
import iuh.fit.watchstore.entity.enums.Role;
import iuh.fit.watchstore.repository.UserRepository;
import iuh.fit.watchstore.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.regex.Pattern;

@Controller
@Slf4j
public class AuthController {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final UserService userService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserService userService,
                          UserRepository userRepository,
                          PasswordEncoder passwordEncoder) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "web/login";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        if (!model.containsAttribute("user")) {
            model.addAttribute("user", new User());
        }
        return "web/register";
    }

    @PostMapping("/register")
    public String processRegister(@ModelAttribute("user") User formUser, Model model) {
        String fullName = formUser.getFullName() != null ? formUser.getFullName().trim() : "";
        String email = formUser.getEmail() != null ? formUser.getEmail().trim().toLowerCase() : "";
        String rawPassword = formUser.getPassword() != null ? formUser.getPassword() : "";
        String phone = formUser.getPhone() != null ? formUser.getPhone().trim() : null;
        String address = formUser.getAddress() != null ? formUser.getAddress().trim() : null;

        // Giữ lại thông tin người dùng đã nhập (trừ mật khẩu) khi báo lỗi
        formUser.setFullName(fullName);
        formUser.setEmail(email);
        formUser.setPhone(phone);
        formUser.setAddress(address);

        if (fullName.isEmpty()) {
            formUser.setPassword("");
            model.addAttribute("error", "Vui lòng nhập họ và tên của bạn.");
            return "web/register";
        }
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            formUser.setPassword("");
            model.addAttribute("error", "Địa chỉ email không hợp lệ. Vui lòng kiểm tra lại.");
            return "web/register";
        }
        if (rawPassword.length() < 6) {
            formUser.setPassword("");
            model.addAttribute("error", "Mật khẩu phải có ít nhất 6 ký tự.");
            return "web/register";
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            formUser.setPassword("");
            model.addAttribute("error", "Email '" + email + "' đã được đăng ký. Vui lòng sử dụng email khác hoặc đăng nhập.");
            return "web/register";
        }

        try {
            User newUser = User.builder()
                    .fullName(fullName)
                    .email(email)
                    .password(passwordEncoder.encode(rawPassword))
                    .phone(phone != null && !phone.isEmpty() ? phone : null)
                    .address(address != null && !address.isEmpty() ? address : null)
                    .role(Role.CUSTOMER)
                    .status(true)
                    .build();

            userService.createUser(newUser);
            return "redirect:/login?registered";
        } catch (DataIntegrityViolationException e) {
            log.warn("Duplicate email during registration for {}: {}", email, e.getMessage());
            formUser.setPassword("");
            model.addAttribute("error", "Email này đã tồn tại trong hệ thống. Vui lòng chọn email khác.");
            return "web/register";
        } catch (Exception e) {
            log.error("Unexpected error while registering user {}: {}", email, e.getMessage(), e);
            formUser.setPassword("");
            model.addAttribute("error", "Không thể tạo tài khoản lúc này. Vui lòng thử lại sau giây lát.");
            return "web/register";
        }
    }
}
