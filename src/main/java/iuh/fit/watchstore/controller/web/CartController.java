package iuh.fit.watchstore.controller.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import iuh.fit.watchstore.dto.CartApiResponseDto;
import iuh.fit.watchstore.dto.CartItem;
import iuh.fit.watchstore.entity.Product;
import iuh.fit.watchstore.exception.OutOfStockException;
import iuh.fit.watchstore.repository.ProductRepository;
import iuh.fit.watchstore.service.CartService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/cart")
@Tag(name = "2. Cart & Compare API", description = "Quản lý giỏ hàng 2 lớp (Session/DB) và so sánh sản phẩm AJAX")
public class CartController {

    public static final String SELECTED_CART_ITEMS_KEY = "SELECTED_CART_ITEM_IDS";
    private final CartService cartService;
    private final ProductRepository productRepository;

    public CartController(CartService cartService, ProductRepository productRepository) {
        this.cartService = cartService;
        this.productRepository = productRepository;
    }

    private String formatVnd(Double price) {
        if (price == null) return "0 đ";
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        return nf.format(price.longValue()) + " đ";
    }

    @GetMapping
    public String viewCart(HttpSession session, Model model) {
        List<CartItem> cartItems = cartService.getCartItems(session);
        if (!cartItems.isEmpty()) {
            List<Long> productIds = cartItems.stream()
                    .map(CartItem::getProductId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            Map<Long, Integer> stockMap = productRepository.findAllById(productIds).stream()
                    .collect(Collectors.toMap(Product::getId, Product::getStock, (a, b) -> a));
            for (CartItem item : cartItems) {
                Integer stock = stockMap.get(item.getProductId());
                if (stock != null) {
                    item.setStock(stock);
                }
            }
        }
        model.addAttribute("cartItems", cartItems);
        return "web/cart";
    }

    @PostMapping("/add")
    public String addToCart(HttpSession session, 
                            @RequestParam Long productId, 
                            @RequestParam(defaultValue = "1") int quantity,
                            RedirectAttributes redirectAttributes) {
        try {
            cartService.addToCart(session, productId, quantity);
            redirectAttributes.addFlashAttribute("success", "Đã thêm sản phẩm vào giỏ hàng thành công!");
        } catch (OutOfStockException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể thêm vào giỏ hàng: " + e.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/buy-now")
    public String buyNow(HttpSession session, 
                         @RequestParam Long productId, 
                         @RequestParam(defaultValue = "1") int quantity,
                         RedirectAttributes redirectAttributes) {
        try {
            cartService.addToCart(session, productId, quantity);
            // Select only this product for checkout
            session.setAttribute(SELECTED_CART_ITEMS_KEY, List.of(productId));
            return "redirect:/checkout";
        } catch (OutOfStockException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/products/" + productId;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể mua hàng: " + e.getMessage());
            return "redirect:/products/" + productId;
        }
    }

    @PostMapping("/update")
    public String updateQuantity(HttpSession session, 
                                 @RequestParam Long productId, 
                                 @RequestParam int quantity,
                                 RedirectAttributes redirectAttributes) {
        try {
            cartService.updateQuantity(session, productId, quantity);
        } catch (OutOfStockException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cart";
    }

    @PostMapping("/remove")
    public String removeFromCart(HttpSession session, @RequestParam Long productId) {
        cartService.removeFromCart(session, productId);
        return "redirect:/cart";
    }

    @PostMapping("/select-for-checkout")
    public String selectForCheckout(@RequestParam(value = "selectedItems", required = false) List<Long> selectedItems,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        if (selectedItems == null || selectedItems.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng chọn ít nhất 1 sản phẩm để thanh toán!");
            return "redirect:/cart";
        }
        session.setAttribute(SELECTED_CART_ITEMS_KEY, selectedItems);
        return "redirect:/checkout";
    }

    // --- REST APIs for AJAX & Realtime UX ---

    @PostMapping("/api/add")
    @ResponseBody
    @Operation(summary = "Thêm đồng hồ vào giỏ hàng (AJAX)")
    public CartApiResponseDto addToCartApi(HttpSession session,
                                           @RequestParam Long productId,
                                           @RequestParam(defaultValue = "1") int quantity) {
        try {
            cartService.addToCart(session, productId, quantity);
            List<CartItem> cart = cartService.getCartItems(session);
            int totalItems = cart.stream().mapToInt(CartItem::getQuantity).sum();
            return CartApiResponseDto.builder()
                    .success(true)
                    .message("Đã thêm sản phẩm vào giỏ hàng thành công!")
                    .totalCartItems(totalItems)
                    .cartCount(cart.size())
                    .build();
        } catch (OutOfStockException e) {
            return CartApiResponseDto.builder()
                    .success(false)
                    .message(e.getMessage())
                    .build();
        } catch (Exception e) {
            return CartApiResponseDto.builder()
                    .success(false)
                    .message("Lỗi thêm giỏ hàng: " + e.getMessage())
                    .build();
        }
    }

    @PostMapping("/api/update")
    @ResponseBody
    @Operation(summary = "Cập nhật số lượng sản phẩm trong giỏ hàng (AJAX)")
    public CartApiResponseDto updateQuantityApi(HttpSession session,
                                                @RequestParam Long productId,
                                                @RequestParam int quantity) {
        try {
            cartService.updateQuantity(session, productId, quantity);
            List<CartItem> cart = cartService.getCartItems(session);

            CartItem updatedItem = cart.stream()
                    .filter(item -> item.getProductId().equals(productId))
                    .findFirst()
                    .orElse(null);

            double itemSubtotal = updatedItem != null ? updatedItem.getPrice() * updatedItem.getQuantity() : 0.0;
            int totalItems = cart.stream().mapToInt(CartItem::getQuantity).sum();
            double totalAmount = cart.stream().mapToDouble(i -> i.getPrice() * i.getQuantity()).sum();

            return CartApiResponseDto.builder()
                    .success(true)
                    .productId(productId)
                    .quantity(updatedItem != null ? updatedItem.getQuantity() : quantity)
                    .stock(updatedItem != null ? updatedItem.getStock() : null)
                    .subtotal(itemSubtotal)
                    .formattedSubtotal(formatVnd(itemSubtotal))
                    .totalCartItems(totalItems)
                    .totalAmount(totalAmount)
                    .formattedTotalAmount(formatVnd(totalAmount))
                    .build();
        } catch (OutOfStockException e) {
            return CartApiResponseDto.builder()
                    .success(false)
                    .message(e.getMessage())
                    .build();
        } catch (Exception e) {
            return CartApiResponseDto.builder()
                    .success(false)
                    .message("Không thể cập nhật số lượng: " + e.getMessage())
                    .build();
        }
    }

    @PostMapping("/api/remove")
    @ResponseBody
    @Operation(summary = "Xóa sản phẩm khỏi giỏ hàng (AJAX)")
    public CartApiResponseDto removeFromCartApi(HttpSession session, @RequestParam Long productId) {
        cartService.removeFromCart(session, productId);
        List<CartItem> cart = cartService.getCartItems(session);
        int totalItems = cart.stream().mapToInt(CartItem::getQuantity).sum();
        double totalAmount = cart.stream().mapToDouble(i -> i.getPrice() * i.getQuantity()).sum();

        return CartApiResponseDto.builder()
                .success(true)
                .message("Đã xóa sản phẩm khỏi giỏ hàng.")
                .productId(productId)
                .cartCount(cart.size())
                .totalCartItems(totalItems)
                .totalAmount(totalAmount)
                .formattedTotalAmount(formatVnd(totalAmount))
                .build();
    }

    @GetMapping("/api/count")
    @ResponseBody
    @Operation(summary = "Lấy tổng số lượng sản phẩm trong giỏ hàng")
    public CartApiResponseDto getCartCount(HttpSession session) {
        List<CartItem> cart = cartService.getCartItems(session);
        int totalItems = cart.stream().mapToInt(CartItem::getQuantity).sum();
        return CartApiResponseDto.builder()
                .success(true)
                .cartCount(cart.size())
                .totalCartItems(totalItems)
                .build();
    }
}
