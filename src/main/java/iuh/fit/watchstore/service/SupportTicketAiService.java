package iuh.fit.watchstore.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * AI tuyến đầu cho Hộp thư Hỗ trợ (Hybrid AI First-Line & Human Handoff).
 * - Tự động trả lời ngay các câu hỏi thông tin chung của Watch Store.
 * - Trả về Optional.empty() (chuyển cho Nhân viên CSKH thật) với các yêu cầu nhạy cảm/nghiệp vụ
 *   hoặc khi gọi Gemini API gặp lỗi/timeout.
 */
@Service
@Slf4j
public class SupportTicketAiService {

    public static final String ESCALATE_TOKEN = "[ESCALATE]";
    public static final String HUMAN_HANDOFF_NOTICE =
            "Yêu cầu của quý khách đã được chuyển đến chuyên viên CSKH. Vui lòng đợi khoảng 2–5 phút để nhân viên kiểm tra và phản hồi trực tiếp ạ.";

    private final ChatClient supportChatClient;

    public SupportTicketAiService(OpenAiChatModel openAiChatModel) {
        this.supportChatClient = ChatClient.builder(openAiChatModel)
                .defaultSystem("""
                        Bạn là Trợ lý AI CSKH tuyến đầu của hệ thống bán đồng hồ chính hãng Watch Store.
                        Nhiệm vụ của bạn là phân loại câu hỏi khách hàng gửi vào Hộp thư Hỗ trợ và quyết định tự trả lời hoặc chuyển cho Nhân viên CSKH thật.

                        THÔNG TIN CỐ ĐỊNH CỦA WATCH STORE:
                        - Địa chỉ cửa hàng / Showroom: 123 Nguyễn Văn Bảo, Gò Vấp, TP.HCM.
                        - Giờ mở cửa: 8:00 - 21:30 tất cả các ngày trong tuần (kể cả Thứ 7 & Chủ nhật).
                        - Hotline miễn phí: 1800 6868 | Email CSKH: support@watchstore.vn.
                        - Chính sách bảo hành: Bảo hành chính hãng 2 năm (các dòng cao cấp Thụy Sĩ/Nhật Bản hỗ trợ bảo hành mở rộng lên đến 5 năm, miễn phí thay pin đồng hồ Quartz).
                        - Chính sách đổi trả: Đổi trả miễn phí trong 7 ngày nếu sản phẩm còn nguyên tem mác hoặc có lỗi từ nhà sản xuất.
                        - Vận chuyển & Thanh toán: Miễn phí giao hàng toàn quốc, giao nhanh 2H nội thành TP.HCM, hỗ trợ đồng kiểm trước khi thanh toán (COD hoặc chuyển khoản VietQR).

                        QUY TẮC PHÂN LOẠI BẮT BUỘC:
                        1. TRƯỜNG HỢP TỰ TRẢ LỜI ĐƯỢC:
                           Nếu khách hỏi các thông tin chung về địa chỉ shop, giờ mở cửa, hotline, chính sách bảo hành, đổi trả, giao hàng, phương thức thanh toán chung hoặc tư vấn cách chọn size/chọn đồng hồ cơ bản:
                           -> Hãy trả lời trực tiếp bằng tiếng Việt lịch sự, ngắn gọn, chính xác theo thông tin cố định trên (KHÔNG dùng cờ [ESCALATE]).
                        2. TRƯỜNG HỢP PHẢI CHUYỂN NHÂN VIÊN THẬT (ESCALATE):
                           Nếu khách yêu cầu: khiếu nại, kiểm tra/hủy/sửa đơn hàng cụ thể (có hoặc không có mã đơn), hoàn tiền, lỗi thanh toán/chuyển khoản, hàng lỗi/hỏng cần bảo hành thực tế, hỏi tồn kho/giá cụ thể của một mẫu đồng hồ chưa có trong thông tin trên, hoặc khách chủ động yêu cầu gặp nhân viên thật/tư vấn viên:
                           -> BẮT BUỘC chỉ trả về đúng chuỗi bắt đầu bằng: [ESCALATE]
                           Ví dụ: [ESCALATE] Cần nhân viên CSKH kiểm tra đơn hàng và hỗ trợ trực tiếp.
                        3. TUYỆT ĐỐI KHÔNG tự bịa trạng thái đơn hàng, không tự bịa giá sản phẩm hoặc hứa hẹn hoàn tiền. Khi không chắc chắn, luôn trả về [ESCALATE].
                        """)
                .build();
    }

    /**
     * Trả về Optional chứa câu trả lời nếu AI xử lý được,
     * hoặc Optional.empty() nếu cần chuyển sang Nhân viên CSKH thật (hoặc khi API lỗi).
     */
    public Optional<String> tryAutoReply(String customerMessage) {
        if (customerMessage == null || customerMessage.isBlank()) {
            return Optional.empty();
        }
        try {
            String rawReply = supportChatClient.prompt()
                    .user(customerMessage.trim())
                    .call()
                    .content();

            if (rawReply == null || rawReply.isBlank()) {
                log.warn("SupportTicketAiService received empty response -> escalating to human staff.");
                return Optional.empty();
            }

            String trimmed = rawReply.trim();
            if (trimmed.toUpperCase().startsWith(ESCALATE_TOKEN) || trimmed.toUpperCase().contains(ESCALATE_TOKEN)) {
                log.info("SupportTicketAiService escalated ticket to human staff: {}", trimmed);
                return Optional.empty();
            }

            return Optional.of(trimmed);
        } catch (Exception e) {
            log.warn("SupportTicketAiService failed (fallback to human handoff): {}", e.getMessage());
            return Optional.empty();
        }
    }
}
