package iuh.fit.watchstore.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Watch Store API — Hệ Thống Thương Mại Điện Tử Đồng Hồ Chính Hãng",
                version = "v4.0",
                description = "Tài liệu REST API tự động (OpenAPI 3 / Swagger UI) cho đồ án môn Lập trình WWW (Java). "
                        + "Bao gồm phân hệ Sản phẩm, Giỏ hàng, So sánh, Thanh toán VietQR/Voucher, Gợi ý & Tư vấn AI (Gemini + MariaDB Vector Store), "
                        + "Thông báo In-App và Hộp thư Hỗ trợ CSKH Hybrid.",
                contact = @Contact(
                        name = "Watch Store Development Team — IUH FIT",
                        email = "support@watchstore.vn"
                ),
                license = @License(
                        name = "Academic Project License (IUH)",
                        url = "https://iuh.edu.vn"
                )
        ),
        servers = {
                @Server(url = "http://localhost:8081", description = "Local Development Server"),
                @Server(url = "/", description = "Current Deployed Server (Railway / Production)")
        }
)
public class OpenApiConfig {
}
