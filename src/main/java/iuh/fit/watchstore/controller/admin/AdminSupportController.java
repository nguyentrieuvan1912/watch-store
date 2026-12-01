package iuh.fit.watchstore.controller.admin;

import iuh.fit.watchstore.entity.SupportTicket;
import iuh.fit.watchstore.entity.enums.TicketStatus;
import iuh.fit.watchstore.repository.SupportTicketRepository;
import iuh.fit.watchstore.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;

@Controller
@RequestMapping("/admin/support")
@RequiredArgsConstructor
public class AdminSupportController {

    private final SupportTicketRepository supportTicketRepository;
    private final NotificationService notificationService;

    @GetMapping
    @Transactional(readOnly = true)
    public String listTickets(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String handler,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        TicketStatus filterStatus = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status.trim())) {
            try {
                filterStatus = TicketStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }

        String filterHandler = null;
        if (handler != null && ("AI".equalsIgnoreCase(handler.trim()) || "HUMAN".equalsIgnoreCase(handler.trim()))) {
            filterHandler = handler.trim().toUpperCase();
        }

        String cleanKeyword = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 5), 50);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        Page<SupportTicket> ticketPage = supportTicketRepository.searchAdminTickets(
                filterStatus, filterHandler, cleanKeyword, pageable);

        model.addAttribute("ticketPage", ticketPage);
        model.addAttribute("tickets", ticketPage.getContent());
        model.addAttribute("selectedStatus", filterStatus != null ? filterStatus.name() : "ALL");
        model.addAttribute("selectedHandler", filterHandler != null ? filterHandler : "ALL");
        model.addAttribute("keyword", keyword);
        model.addAttribute("allCount", supportTicketRepository.count());
        model.addAttribute("openCount", supportTicketRepository.countByStatus(TicketStatus.OPEN));
        model.addAttribute("repliedCount", supportTicketRepository.countByStatus(TicketStatus.REPLIED));
        model.addAttribute("closedCount", supportTicketRepository.countByStatus(TicketStatus.CLOSED));
        return "admin/support";
    }

    @PostMapping("/{id}/reply")
    @Transactional
    public String replyTicket(@PathVariable Long id,
                              @RequestParam String adminReply,
                              RedirectAttributes redirectAttributes) {
        if (adminReply == null || adminReply.isBlank()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Vui lòng nhập nội dung phản hồi trước khi gửi.");
            return "redirect:/admin/support";
        }

        SupportTicket ticket = supportTicketRepository.findById(id).orElse(null);
        if (ticket == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy yêu cầu hỗ trợ #" + id);
            return "redirect:/admin/support";
        }

        ticket.setAdminReply(adminReply.trim());
        ticket.setHandledByAi(false);
        ticket.setRepliedAt(LocalDateTime.now());
        ticket.setStatus(TicketStatus.REPLIED);
        supportTicketRepository.save(ticket);

        notificationService.notifySupportTicketReplied(ticket);

        redirectAttributes.addFlashAttribute("successMessage", "Đã gửi phản hồi cho yêu cầu #" + id + " thành công!");
        return "redirect:/admin/support";
    }

    @PostMapping("/{id}/close")
    @Transactional
    public String closeTicket(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        supportTicketRepository.findById(id).ifPresent(ticket -> {
            ticket.setStatus(TicketStatus.CLOSED);
            supportTicketRepository.save(ticket);
        });
        redirectAttributes.addFlashAttribute("successMessage", "Đã đóng yêu cầu hỗ trợ #" + id + ".");
        return "redirect:/admin/support";
    }

    @PostMapping("/{id}/reopen")
    @Transactional
    public String reopenTicket(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        SupportTicket ticket = supportTicketRepository.findById(id).orElse(null);
        if (ticket == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy yêu cầu hỗ trợ #" + id);
            return "redirect:/admin/support";
        }
        ticket.setStatus(TicketStatus.OPEN);
        supportTicketRepository.save(ticket);
        redirectAttributes.addFlashAttribute("successMessage", "Đã mở lại yêu cầu hỗ trợ #" + id + " sang trạng thái Chờ xử lý!");
        return "redirect:/admin/support";
    }
}
