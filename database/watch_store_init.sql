-- ============================================================================
-- WATCH STORE — CLEAN DATABASE SCHEMA & INITIAL SEED SCRIPT (MariaDB 10.6+ / 11.7+)
-- Phục vụ khởi chạy nhanh Local Setup (Docker Compose hoặc import thủ công).
-- Lưu ý: Khi khởi động ứng dụng Spring Boot, DataInitializer sẽ tự động bổ sung
-- đủ 100+ mẫu đồng hồ chính hãng (chỉ INSERT mục còn thiếu, không ghi đè dữ liệu thật)
-- và Spring AI tự khởi tạo bảng vector_store khi dùng MariaDB 11.7+.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `watch_store`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `watch_store`;

SET FOREIGN_KEY_CHECKS = 0;

-- 1. Thương hiệu đồng hồ
CREATE TABLE IF NOT EXISTS `brands` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_brands_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Danh mục sản phẩm
CREATE TABLE IF NOT EXISTS `categories` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_categories_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Tài khoản người dùng
CREATE TABLE IF NOT EXISTS `users` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `email` VARCHAR(255) NOT NULL,
  `password` VARCHAR(255) NOT NULL,
  `full_name` VARCHAR(255) NOT NULL,
  `phone` VARCHAR(50) DEFAULT NULL,
  `address` VARCHAR(500) DEFAULT NULL,
  `province` VARCHAR(150) DEFAULT NULL,
  `district` VARCHAR(150) DEFAULT NULL,
  `ward` VARCHAR(150) DEFAULT NULL,
  `street_address` VARCHAR(255) DEFAULT NULL,
  `avatar` VARCHAR(500) DEFAULT NULL,
  `role` VARCHAR(50) NOT NULL DEFAULT 'CUSTOMER',
  `status` BIT(1) DEFAULT b'1',
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_users_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Sản phẩm đồng hồ
CREATE TABLE IF NOT EXISTS `products` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(255) NOT NULL,
  `model` VARCHAR(255) NOT NULL,
  `price` DOUBLE NOT NULL,
  `stock` INT NOT NULL,
  `image` VARCHAR(1000) DEFAULT NULL,
  `description` TEXT DEFAULT NULL,
  `gender` VARCHAR(50) DEFAULT NULL,
  `movement` VARCHAR(255) DEFAULT NULL,
  `case_material` VARCHAR(255) DEFAULT NULL,
  `strap_material` VARCHAR(255) DEFAULT NULL,
  `water_resistance` VARCHAR(100) DEFAULT NULL,
  `warranty` VARCHAR(100) DEFAULT NULL,
  `status` BIT(1) DEFAULT b'1',
  `version` BIGINT DEFAULT 0,
  `category_id` BIGINT DEFAULT NULL,
  `brand_id` BIGINT DEFAULT NULL,
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_products_model` (`model`),
  KEY `idx_products_category` (`category_id`),
  KEY `idx_products_brand` (`brand_id`),
  CONSTRAINT `fk_products_category` FOREIGN KEY (`category_id`) REFERENCES `categories` (`id`),
  CONSTRAINT `fk_products_brand` FOREIGN KEY (`brand_id`) REFERENCES `brands` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Mã giảm giá (Vouchers)
CREATE TABLE IF NOT EXISTS `vouchers` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(50) NOT NULL,
  `description` VARCHAR(500) DEFAULT NULL,
  `discount_type` VARCHAR(20) NOT NULL,
  `discount_value` DECIMAL(15,2) NOT NULL,
  `max_discount_amount` DECIMAL(15,2) DEFAULT NULL,
  `min_order_amount` DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  `usage_limit` INT NOT NULL DEFAULT 100,
  `used_count` INT NOT NULL DEFAULT 0,
  `start_date` DATETIME(6) DEFAULT NULL,
  `end_date` DATETIME(6) DEFAULT NULL,
  `active` BIT(1) NOT NULL DEFAULT b'1',
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_vouchers_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Thanh toán
CREATE TABLE IF NOT EXISTS `payments` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `method` VARCHAR(30) NOT NULL,
  `status` VARCHAR(30) NOT NULL,
  `transaction_id` VARCHAR(255) DEFAULT NULL,
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Đơn hàng
CREATE TABLE IF NOT EXISTS `orders` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `receiver_name` VARCHAR(255) NOT NULL,
  `phone` VARCHAR(50) NOT NULL,
  `address` VARCHAR(500) NOT NULL,
  `note` TEXT DEFAULT NULL,
  `total_amount` DOUBLE NOT NULL,
  `voucher_code` VARCHAR(50) DEFAULT NULL,
  `discount_amount` DECIMAL(15,2) DEFAULT 0.00,
  `status` VARCHAR(30) NOT NULL,
  `user_id` BIGINT NOT NULL,
  `payment_id` BIGINT DEFAULT NULL,
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_orders_user` (`user_id`),
  KEY `idx_orders_payment` (`payment_id`),
  CONSTRAINT `fk_orders_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_orders_payment` FOREIGN KEY (`payment_id`) REFERENCES `payments` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Chi tiết đơn hàng
CREATE TABLE IF NOT EXISTS `order_details` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_id` BIGINT NOT NULL,
  `product_id` BIGINT NOT NULL,
  `quantity` INT NOT NULL,
  `unit_price` DOUBLE NOT NULL,
  `subtotal` DOUBLE NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_od_order` (`order_id`),
  KEY `idx_od_product` (`product_id`),
  CONSTRAINT `fk_od_order` FOREIGN KEY (`order_id`) REFERENCES `orders` (`id`),
  CONSTRAINT `fk_od_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. Giỏ hàng lưu DB
CREATE TABLE IF NOT EXISTS `carts` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `updated_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_carts_user` (`user_id`),
  CONSTRAINT `fk_carts_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `cart_items` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `cart_id` BIGINT NOT NULL,
  `product_id` BIGINT NOT NULL,
  `quantity` INT NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ci_cart` (`cart_id`),
  KEY `idx_ci_product` (`product_id`),
  CONSTRAINT `fk_ci_cart` FOREIGN KEY (`cart_id`) REFERENCES `carts` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_ci_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Đánh giá sản phẩm xác thực
CREATE TABLE IF NOT EXISTS `product_reviews` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `product_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `rating` INT NOT NULL,
  `comment` TEXT NOT NULL,
  `admin_reply` TEXT DEFAULT NULL,
  `replied_at` DATETIME(6) DEFAULT NULL,
  `approved` BIT(1) NOT NULL DEFAULT b'1',
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_reviews_product` (`product_id`),
  KEY `idx_reviews_user` (`user_id`),
  CONSTRAINT `fk_reviews_product` FOREIGN KEY (`product_id`) REFERENCES `products` (`id`),
  CONSTRAINT `fk_reviews_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. Thông báo In-App
CREATE TABLE IF NOT EXISTS `notifications` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `title` VARCHAR(255) NOT NULL,
  `content` TEXT NOT NULL,
  `type` VARCHAR(40) NOT NULL,
  `link` VARCHAR(255) DEFAULT NULL,
  `is_read` BIT(1) NOT NULL DEFAULT b'0',
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_notif_user` (`user_id`),
  CONSTRAINT `fk_notif_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. Hộp thư hỗ trợ CSKH Hybrid
CREATE TABLE IF NOT EXISTS `support_tickets` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT DEFAULT NULL,
  `customer_name` VARCHAR(120) NOT NULL,
  `customer_contact` VARCHAR(160) NOT NULL,
  `message` TEXT NOT NULL,
  `admin_reply` TEXT DEFAULT NULL,
  `handled_by_ai` BIT(1) NOT NULL DEFAULT b'0',
  `status` VARCHAR(30) NOT NULL DEFAULT 'OPEN',
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  `replied_at` DATETIME(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_tickets_user` (`user_id`),
  CONSTRAINT `fk_tickets_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. Theo dõi hành vi AI Personalization
CREATE TABLE IF NOT EXISTS `user_tracking` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT DEFAULT NULL,
  `session_id` VARCHAR(120) NOT NULL,
  `action_type` VARCHAR(40) NOT NULL,
  `product_id` BIGINT DEFAULT NULL,
  `search_keyword` VARCHAR(255) DEFAULT NULL,
  `created_at` DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_tracking_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;

-- ============================================================================
-- INITIAL SEED DATA (Idempotent INSERT IGNORE)
-- ============================================================================

INSERT IGNORE INTO `categories` (`id`, `name`) VALUES
  (1, 'Đồng hồ Cao cấp (Luxury)'),
  (2, 'Đồng hồ Thông minh (Smartwatch)'),
  (3, 'Đồng hồ Thể thao (Diver/Sport)'),
  (4, 'Đồng hồ Trẻ em (Kids)'),
  (5, 'Classic Nam'),
  (6, 'Thời trang Nữ');

INSERT IGNORE INTO `brands` (`id`, `name`) VALUES
  (1, 'Casio'),
  (2, 'Seiko'),
  (3, 'Citizen'),
  (4, 'Orient'),
  (5, 'Tissot'),
  (6, 'Daniel Wellington'),
  (7, 'Fossil'),
  (8, 'Hamilton'),
  (9, 'Longines'),
  (10, 'Garmin'),
  (11, 'Omega'),
  (12, 'TAG Heuer'),
  (13, 'Bulova'),
  (14, 'Certina'),
  (15, 'Timex');

-- Tài khoản mẫu (Mật khẩu gốc: 123456 — BCrypt hash chuẩn)
INSERT IGNORE INTO `users` (`id`, `email`, `password`, `full_name`, `phone`, `address`, `province`, `district`, `ward`, `street_address`, `role`, `status`) VALUES
  (1, 'admin@watchstore.com', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Admin Manager', '18006868', '12 Nguyễn Văn Bảo, Gò Vấp, TP.HCM', 'TP. Hồ Chí Minh', 'Quận Gò Vấp', 'Phường 4', '12 Nguyễn Văn Bảo', 'ADMIN', b'1'),
  (2, 'customer@gmail.com', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Nguyễn Minh Khang', '0909123456', '123 Điện Biên Phủ, Quận Ba Đình, Hà Nội', 'Thành phố Hà Nội', 'Quận Ba Đình', 'Phường Điện Biên', '123 Điện Biên Phủ', 'CUSTOMER', b'1');

-- 3 Mã giảm giá mẫu mặc định
INSERT IGNORE INTO `vouchers` (`code`, `description`, `discount_type`, `discount_value`, `max_discount_amount`, `min_order_amount`, `usage_limit`, `used_count`, `start_date`, `end_date`, `active`) VALUES
  ('WELCOME10', 'Giảm 10% tối đa 1.000.000đ cho khách hàng mới (đơn từ 2.000.000đ)', 'PERCENT', 10.00, 1000000.00, 2000000.00, 200, 0, NOW() - INTERVAL 1 DAY, NOW() + INTERVAL 1 YEAR, b'1'),
  ('LUXURY500K', 'Giảm trực tiếp 500.000đ cho đơn đồng hồ cao cấp từ 5.000.000đ', 'FIXED', 500000.00, NULL, 5000000.00, 100, 0, NOW() - INTERVAL 1 DAY, NOW() + INTERVAL 1 YEAR, b'1'),
  ('VIP20', 'Ưu đãi VIP giảm 20% tối đa 3.000.000đ cho đơn từ 15.000.000đ', 'PERCENT', 20.00, 3000000.00, 15000000.00, 50, 0, NOW() - INTERVAL 1 DAY, NOW() + INTERVAL 1 YEAR, b'1');
